package com.nicheflow.controller;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.nicheflow.dto.ListingPhotoResponse;
import com.nicheflow.model.ListingPhoto;
import com.nicheflow.security.AuthenticatedUser;
import com.nicheflow.service.ListingPhotoService;

@RestController
@RequestMapping("/api/listings/{listingId}/photos")
public class ListingPhotoController {

    private final ListingPhotoService photoService;

    public ListingPhotoController(ListingPhotoService photoService) {
        this.photoService = photoService;
    }

    @GetMapping
    public List<ListingPhotoResponse> list(
            @PathVariable Long listingId) {
        return photoService.listPhotoIds(listingId).stream()
                .map(photoId -> ListingPhotoResponse.from(listingId, photoId))
                .toList();
    }

    @GetMapping("/{photoId}")
    public ResponseEntity<byte[]> get(@PathVariable Long listingId,
            @PathVariable Long photoId) {
        ListingPhoto photo = photoService.findPublicPhoto(listingId, photoId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(CacheControl.noCache())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(photo.getImageData());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ListingPhotoResponse> upload(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long listingId,
            @RequestPart("photo") MultipartFile photo) {
        ListingPhoto created = photoService.upload(caller, listingId, photo);
        return ResponseEntity.status(201)
                .body(ListingPhotoResponse.from(listingId, created.getId()));
    }

    @DeleteMapping("/{photoId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @PathVariable Long listingId, @PathVariable Long photoId) {
        photoService.delete(caller, listingId, photoId);
        return ResponseEntity.noContent().build();
    }
}
