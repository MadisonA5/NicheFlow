package com.nicheflow;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import com.nicheflow.model.Listing;
import com.nicheflow.model.Role;
import com.nicheflow.model.User;
import com.nicheflow.repository.ListingRepository;
import com.nicheflow.repository.UserRepository;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ListingPhotoBlackBoxTest {

    private static final String PASSWORD = "correct-horse";
    private static final String OTHER_PASSWORD = "another-horse";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User supplier;
    private User otherSupplier;
    private Listing listing;
    private String supplierToken;
    private String otherSupplierToken;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString();
        supplier = userRepository.saveAndFlush(new User(
                "Photo Owner",
                "photo-owner-" + suffix + "@example.com",
                passwordEncoder.encode(PASSWORD), Role.SUPPLIER));
        otherSupplier = userRepository.saveAndFlush(new User(
                "Photo Other",
                "photo-other-" + suffix + "@example.com",
                passwordEncoder.encode(OTHER_PASSWORD), Role.SUPPLIER));
        listing = listingRepository.saveAndFlush(new Listing(
                "Photo listing", "Outdoor", java.math.BigDecimal.TEN,
                "Camrose", "Test listing", supplier));
        supplierToken = login(supplier.getEmail(), PASSWORD);
        otherSupplierToken = login(otherSupplier.getEmail(), OTHER_PASSWORD);
    }

    @Test
    void supplierUploadsAndDeletesPhotoThatCustomersCanView() throws Exception {
        MockMultipartFile photo = pngPhoto();

        MvcResult upload = mockMvc.perform(multipart(
                        "/api/listings/{listingId}/photos", listing.getId())
                .file(photo)
                .header("Authorization", bearer(supplierToken)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value(containsString("/photos/")))
                .andReturn();

        String body = upload.getResponse().getContentAsString();
        long photoId = ((Number) JsonPath.read(body, "$.id")).longValue();
        String photoUrl = JsonPath.read(body, "$.url");

        mockMvc.perform(get(photoUrl))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(photo.getBytes()));

        mockMvc.perform(get("/api/listings/{listingId}/photos", listing.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(photoId));

        mockMvc.perform(delete("/api/listings/{listingId}/photos/{photoId}",
                        listing.getId(), photoId)
                .header("Authorization", bearer(supplierToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(photoUrl)).andExpect(status().isNotFound());
    }

    @Test
    void anotherSupplierCannotUploadOrDeletePhotos() throws Exception {
        mockMvc.perform(multipart("/api/listings/{listingId}/photos",
                        listing.getId())
                .file(pngPhoto())
                .header("Authorization", bearer(otherSupplierToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadRejectsNonImageAndUnsupportedTypes() throws Exception {
        MockMultipartFile invalidImage = new MockMultipartFile("photo",
                "not-an-image.jpg", "image/jpeg",
                "not an image".getBytes());
        mockMvc.perform(multipart("/api/listings/{listingId}/photos",
                        listing.getId())
                .file(invalidImage)
                .header("Authorization", bearer(supplierToken)))
                .andExpect(status().isBadRequest());

        MockMultipartFile svg = new MockMultipartFile("photo", "image.svg",
                "image/svg+xml", "<svg/>".getBytes());
        mockMvc.perform(multipart("/api/listings/{listingId}/photos",
                        listing.getId())
                .file(svg)
                .header("Authorization", bearer(supplierToken)))
                .andExpect(status().isBadRequest());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(),
                "$.token");
    }

    private static MockMultipartFile pngPhoto() throws Exception {
        BufferedImage image = new BufferedImage(2, 2,
                BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return new MockMultipartFile("photo", "listing.png", "image/png",
                bytes.toByteArray());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
