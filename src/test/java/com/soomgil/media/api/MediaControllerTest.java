package com.soomgil.media.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.global.storage.ObjectStorageGateway;
import com.soomgil.global.storage.StorageObjectKey;
import com.soomgil.media.api.dto.CreateMediaFileRequest;
import com.soomgil.media.api.dto.CreateUploadUrlRequest;
import com.soomgil.media.application.command.dto.CreateMediaFileCommand;
import com.soomgil.media.application.command.dto.CreateUploadUrlCommand;
import com.soomgil.media.application.command.dto.UploadUrlView;
import com.soomgil.media.application.command.handler.CreateMediaFileCommandHandler;
import com.soomgil.media.application.port.LinkedMediaResourceAuthorizer;
import com.soomgil.media.application.port.MediaFileRepository;
import com.soomgil.media.application.service.MediaService;
import com.soomgil.media.domain.model.MediaFileMetadata;
import com.soomgil.media.domain.model.MediaPurpose;
import com.soomgil.media.domain.policy.MediaObjectKeyPolicy;
import com.soomgil.media.domain.policy.MediaUploadPolicy;
import com.soomgil.media.infrastructure.persistence.mapper.MediaUploadIntentMapper;
import java.net.URI;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class MediaControllerTest {

	private static final UUID USER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
	private static final UUID MEDIA_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
	private MediaService mediaService;
	private ObjectMapper objectMapper;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mediaService = mock(MediaService.class);
		objectMapper = Jackson2ObjectMapperBuilder.json()
			.featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
			.build();
		mockMvc = MockMvcBuilders.standaloneSetup(new MediaController(mediaService))
			.setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
			.build();
	}

	@Test
	void createsUploadUrlUsingContractPath() throws Exception {
		when(mediaService.createUploadUrl(any())).thenReturn(new UploadUrlView(
			URI.create("https://storage.example.com/upload"), "PUT", "media/key.jpg",
			Map.of("Content-Type", "image/jpeg"), OffsetDateTime.parse("2026-06-20T12:10:00Z")
		));

		mockMvc.perform(post("/api/v1/media/upload-urls")
				.principal(principal())
				.contentType("application/json")
				.content(objectMapper.writeValueAsString(new CreateUploadUrlRequest(
					"avatar.jpg", "image/jpeg", 1024L, MediaPurpose.PROFILE_IMAGE
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.method").value("PUT"))
			.andExpect(jsonPath("$.objectKey").value("media/key.jpg"));

		verify(mediaService).createUploadUrl(new CreateUploadUrlCommand(
			USER_ID, "avatar.jpg", "image/jpeg", 1024L, MediaPurpose.PROFILE_IMAGE
		));
	}

	@Test
	void registersMediaFileUsingContractPath() throws Exception {
		when(mediaService.createMediaFile(any())).thenReturn(mediaFile());

		mockMvc.perform(post("/api/v1/media/files")
				.principal(principal())
				.contentType("application/json")
				.content(objectMapper.writeValueAsString(new CreateMediaFileRequest(
					"media/key.jpg", null, "image/jpeg", 1024L, 100, 100, null, null
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(MEDIA_ID.toString()))
			.andExpect(jsonPath("$.status").value("ACTIVE"));

		verify(mediaService).createMediaFile(new CreateMediaFileCommand(
			USER_ID, "media/key.jpg", null, "image/jpeg", 1024L, 100, 100, null, null
		));
	}

	@Test
	void deletesMediaFileUsingContractPath() throws Exception {
		mockMvc.perform(delete("/api/v1/media/files/{mediaFileId}", MEDIA_ID).principal(principal()))
			.andExpect(status().isNoContent());

		verify(mediaService).deleteMediaFile(USER_ID, MEDIA_ID);
	}

	@Test
	void servesPrivateMapOverlayOnlyToActiveTripMember() {
		UUID tripId = UUID.randomUUID();
		MediaFileRepository repository = mock(MediaFileRepository.class);
		ObjectStorageGateway storage = mock(ObjectStorageGateway.class);
		LinkedMediaResourceAuthorizer authorizer = mock(LinkedMediaResourceAuthorizer.class);
		StorageObjectKey key = new StorageObjectKey("media/" + USER_ID + "/map-overlay/file.png");
		MediaFileMetadata metadata = new MediaFileMetadata(
			MEDIA_ID, USER_ID, "S3_COMPATIBLE", "bucket", key, null, "image/png", 3L,
			10, 10, "TRIP", tripId, "ACTIVE", OffsetDateTime.parse("2026-06-20T12:00:00Z"), null, null
		);
		when(repository.findById(MEDIA_ID)).thenReturn(metadata);
		when(authorizer.canLink(USER_ID, "TRIP", tripId)).thenReturn(true);
		when(storage.read(key)).thenReturn(new byte[] { 1, 2, 3 });
		MediaController controller = contentController(repository, storage, authorizer);

		var response = controller.getContent(MEDIA_ID, principal());

		assertThat(response.getBody()).containsExactly(1, 2, 3);
		assertThat(response.getHeaders().getContentType().toString()).isEqualTo("image/png");
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-cache");
		verify(authorizer).canLink(USER_ID, "TRIP", tripId);
	}

	@Test
	void rejectsInvalidMimeBeforeReadingStorage() {
		var repository = mock(MediaFileRepository.class);
		var storage = mock(ObjectStorageGateway.class);
		var authorizer = mock(LinkedMediaResourceAuthorizer.class);
		var key = new StorageObjectKey("media/" + USER_ID + "/trip-record/old.png");
		when(repository.findById(MEDIA_ID)).thenReturn(new MediaFileMetadata(
			MEDIA_ID, USER_ID, "S3_COMPATIBLE", "bucket", key, null, "invalid", 3L,
			10, 10, null, null, "ACTIVE", OffsetDateTime.parse("2026-06-20T12:00:00Z"), null, null
		));
		when(authorizer.canLink(null, "PUBLISHED_MEDIA", MEDIA_ID)).thenReturn(true);
		var controller = contentController(repository, storage, authorizer);

		assertThatThrownBy(() -> controller.getContent(MEDIA_ID, null))
			.isInstanceOf(org.springframework.http.InvalidMediaTypeException.class);
		verifyNoInteractions(storage);
	}

	@Test
	void servesLegacyRecordPhotoOnlyWhilePubliclyPublished() {
		MediaFileRepository repository = mock(MediaFileRepository.class);
		ObjectStorageGateway storage = mock(ObjectStorageGateway.class);
		LinkedMediaResourceAuthorizer authorizer = mock(LinkedMediaResourceAuthorizer.class);
		StorageObjectKey key = new StorageObjectKey("media/" + USER_ID + "/trip-record/old.png");
		when(repository.findById(MEDIA_ID)).thenReturn(new MediaFileMetadata(
			MEDIA_ID, USER_ID, "S3_COMPATIBLE", "bucket", key, null, "image/png", 3L,
			10, 10, null, null, "ACTIVE", OffsetDateTime.parse("2026-06-20T12:00:00Z"), null, null
		));
		when(storage.read(key)).thenReturn(new byte[] {1, 2, 3});
		MediaController controller = contentController(repository, storage, authorizer);
		when(authorizer.canLink(null, "PUBLISHED_MEDIA", MEDIA_ID)).thenReturn(true);
		assertThat(controller.getContent(MEDIA_ID, null).getBody()).containsExactly(1, 2, 3);
		when(authorizer.canLink(null, "PUBLISHED_MEDIA", MEDIA_ID)).thenReturn(false);
		assertThatThrownBy(() -> controller.getContent(MEDIA_ID, null))
			.isInstanceOfSatisfying(BusinessException.class, exception ->
				assertThat(exception.errorCode()).isEqualTo(ErrorCode.FORBIDDEN));
	}

	@Test
	void rejectsUnauthenticatedPrivateMapOverlayWithoutReadingStorage() {
		MediaFileRepository repository = mock(MediaFileRepository.class);
		ObjectStorageGateway storage = mock(ObjectStorageGateway.class);
		LinkedMediaResourceAuthorizer authorizer = mock(LinkedMediaResourceAuthorizer.class);
		StorageObjectKey key = new StorageObjectKey("media/" + USER_ID + "/map-overlay/file.png");
		when(repository.findById(MEDIA_ID)).thenReturn(new MediaFileMetadata(
			MEDIA_ID, USER_ID, "S3_COMPATIBLE", "bucket", key, null, "image/png", 3L,
			10, 10, "TRIP", UUID.randomUUID(), "ACTIVE", OffsetDateTime.parse("2026-06-20T12:00:00Z"), null, null
		));
		MediaController controller = contentController(repository, storage, authorizer);

		assertThatThrownBy(() -> controller.getContent(MEDIA_ID, () -> "invalid-user-id"))
			.isInstanceOfSatisfying(BusinessException.class, exception ->
				assertThat(exception.errorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
		verifyNoInteractions(storage, authorizer);
	}

	private MediaController contentController(
		MediaFileRepository repository,
		ObjectStorageGateway storage,
		LinkedMediaResourceAuthorizer authorizer
	) {
		return new MediaController(new MediaService(
			mock(CreateMediaFileCommandHandler.class), repository, storage, new MediaObjectKeyPolicy(),
			authorizer, new MediaUploadPolicy(), mock(MediaUploadIntentMapper.class), mock(TimeProvider.class)
		));
	}

	private Principal principal() {
		return () -> USER_ID.toString();
	}

	private MediaFileMetadata mediaFile() {
		return new MediaFileMetadata(
			MEDIA_ID, USER_ID, "S3_COMPATIBLE", "bucket", new StorageObjectKey("media/key.jpg"),
			URI.create("https://cdn.example.com/media/key.jpg"), "image/jpeg", 1024L,
			100, 100, null, null, "ACTIVE", OffsetDateTime.parse("2026-06-20T12:00:00Z"), null, null
		);
	}
}
