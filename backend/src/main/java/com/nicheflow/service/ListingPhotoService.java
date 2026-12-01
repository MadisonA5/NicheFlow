package com.nicheflow.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.nicheflow.exception.InvalidListingPhotoException;
import com.nicheflow.exception.ListingAccessDeniedException;
import com.nicheflow.exception.ListingNotFoundException;
import com.nicheflow.model.Listing;
import com.nicheflow.model.ListingPhoto;
import com.nicheflow.model.Role;
import com.nicheflow.repository.ListingPhotoRepository;
import com.nicheflow.repository.ListingRepository;
import com.nicheflow.security.AuthenticatedUser;

@Service
public class ListingPhotoService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 20_000_000L;
    private static final int MAX_DIMENSION = 8_192;
    private static final int MAX_PHOTOS_PER_LISTING = 5;
    private static final Set<String> ACCEPTED_FORMATS = Set.of("jpeg", "png");

    private final ListingRepository listingRepository;
    private final ListingPhotoRepository photoRepository;

    public ListingPhotoService(ListingRepository listingRepository,
            ListingPhotoRepository photoRepository) {
        this.listingRepository = listingRepository;
        this.photoRepository = photoRepository;
    }

    @Transactional(readOnly = true)
    public List<Long> listPhotoIds(Long listingId) {
        requireActiveListing(listingId);
        return photoRepository.findByListingIdOrderByIdAsc(listingId).stream()
                .map(ListingPhoto::getId)
                .toList();
    }

    @Transactional(readOnly = true)
    public ListingPhoto findPublicPhoto(Long listingId, Long photoId) {
        requireActiveListing(listingId);
        return photoRepository.findByIdAndListingId(photoId, listingId)
                .orElseThrow(() -> new ListingNotFoundException(listingId));
    }

    @Transactional
    public ListingPhoto upload(AuthenticatedUser caller, Long listingId,
            MultipartFile file) {
        Listing listing = requireOwnedListingForUpdate(caller, listingId);
        if (file == null || file.isEmpty()) {
            throw new InvalidListingPhotoException("Choose a photo to upload.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new InvalidListingPhotoException(
                    "Each photo must be 5 MB or smaller.");
        }
        if (photoRepository.countByListingId(listingId)
                >= MAX_PHOTOS_PER_LISTING) {
            throw new InvalidListingPhotoException(
                    "A listing can have at most 5 photos.");
        }

        ValidatedPhoto photo = validate(file);
        return photoRepository.save(new ListingPhoto(listing,
                photo.contentType(), photo.data()));
    }

    @Transactional
    public void delete(AuthenticatedUser caller, Long listingId, Long photoId) {
        requireOwnedListingForUpdate(caller, listingId);
        ListingPhoto photo = photoRepository
                .findByIdAndListingId(photoId, listingId)
                .orElseThrow(() -> new ListingNotFoundException(listingId));
        photoRepository.delete(photo);
    }

    private Listing requireOwnedListingForUpdate(AuthenticatedUser caller,
            Long listingId) {
        if (caller.role() != Role.SUPPLIER) {
            throw new ListingAccessDeniedException();
        }
        Listing listing = listingRepository.findByIdForUpdate(listingId)
                .orElseThrow(() -> new ListingNotFoundException(listingId));
        if (!listing.getSupplier().getId().equals(caller.id())) {
            throw new ListingAccessDeniedException();
        }
        return listing;
    }

    private Listing requireActiveListing(Long listingId) {
        return listingRepository.findActiveById(listingId)
                .orElseThrow(() -> new ListingNotFoundException(listingId));
    }

    private static ValidatedPhoto validate(MultipartFile file) {
        String declaredType = file.getContentType();
        if (declaredType == null
                || !Set.of("image/jpeg", "image/png").contains(
                        declaredType.toLowerCase(Locale.ROOT))) {
            throw new InvalidListingPhotoException(
                    "Only JPEG and PNG photos are supported.");
        }

        try {
            byte[] data = file.getBytes();
            try (ImageInputStream input = ImageIO.createImageInputStream(
                    new ByteArrayInputStream(data))) {
                if (input == null) {
                    throw new InvalidListingPhotoException(
                            "The uploaded file is not a valid image.");
                }
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw new InvalidListingPhotoException(
                            "The uploaded file is not a valid image.");
                }
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    String format = reader.getFormatName()
                            .toLowerCase(Locale.ROOT);
                    if (format.equals("jpg")) {
                        format = "jpeg";
                    }
                    if (!ACCEPTED_FORMATS.contains(format)
                            || !declaredType.equalsIgnoreCase(
                                    "image/" + format)) {
                        throw new InvalidListingPhotoException(
                                "The photo content must match its JPEG or PNG file type.");
                    }

                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width <= 0 || height <= 0
                            || width > MAX_DIMENSION
                            || height > MAX_DIMENSION
                            || (long) width * height > MAX_PIXELS) {
                        throw new InvalidListingPhotoException(
                                "The photo dimensions are too large.");
                    }
                    if (reader.read(0) == null) {
                        throw new InvalidListingPhotoException(
                                "The uploaded file is not a valid image.");
                    }
                } finally {
                    reader.dispose();
                }
            }
            return new ValidatedPhoto(declaredType.toLowerCase(Locale.ROOT),
                    data);
        } catch (IOException readFailure) {
            throw new InvalidListingPhotoException(
                    "The uploaded photo could not be read.", readFailure);
        }
    }

    private record ValidatedPhoto(String contentType, byte[] data) {
    }
}
