package com.soomgil.media.application.command.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.global.storage.ObjectStorageGateway;
import com.soomgil.global.storage.PresignedStorageRead;
import com.soomgil.global.storage.PresignedStorageUpload;
import com.soomgil.global.storage.StorageObjectKey;
import com.soomgil.global.storage.StorageObjectMetadata;
import com.soomgil.global.storage.StorageReadRequest;
import com.soomgil.global.storage.StorageUploadRequest;
import com.soomgil.global.storage.StoredObject;
import com.soomgil.media.application.command.dto.CreateMediaFileCommand;
import com.soomgil.media.application.command.dto.CreateUploadUrlCommand;
import com.soomgil.media.application.port.LinkedMediaResourceAuthorizer;
import com.soomgil.media.application.port.MediaFileRepository;
import com.soomgil.media.application.service.MediaService;
import com.soomgil.media.domain.model.MediaFileMetadata;
import com.soomgil.media.domain.model.MediaPurpose;
import com.soomgil.media.domain.policy.MediaObjectKeyPolicy;
import com.soomgil.media.domain.policy.MediaUploadPolicy;
import com.soomgil.media.infrastructure.persistence.mapper.MediaUploadIntentMapper;
import com.soomgil.media.infrastructure.persistence.row.MediaUploadIntentRow;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class MediaApplicationTest {

	private static final UUID USER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
	private static final UUID OTHER_USER_ID = UUID.fromString("10000000-0000-0000-0000-000000000002");
	private static final UUID GENERATED_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
	private static final Instant NOW = Instant.parse("2026-06-20T12:00:00Z");
	private static final TimeProvider TIME = () -> NOW;
	private static final Supplier<UUID> IDS = () -> GENERATED_ID;

	private final MediaUploadPolicy uploadPolicy = new MediaUploadPolicy();
	private final MediaObjectKeyPolicy keyPolicy = new MediaObjectKeyPolicy();

	@Test
	void createsPresignedUploadForOwnedPurposeKey() {
		FakeStorage storage = new FakeStorage();
		MediaService service = mediaService(storage, new FakeRepository());

		var result = service.createUploadUrl(new CreateUploadUrlCommand(
			USER_ID, "../../avatar.jpg", "image/jpeg", 1024L, MediaPurpose.PROFILE_IMAGE
		));

		assertThat(result.objectKey()).startsWith("media/" + USER_ID + "/profile-image/").endsWith(".jpg");
		assertThat(storage.uploadRequest.objectKey().value()).isEqualTo(result.objectKey());
		assertThat(result.method()).isEqualTo("PUT");
		assertThat(storage.uploadRequest.contentType()).isEqualTo("image/jpeg");
		assertThat(storage.uploadRequest.byteSize()).isEqualTo(1024L);
	}

	@Test
	void registersVerifiedObjectAndSuppressesPrivatePublicUrl() throws IOException {
		FakeStorage storage = new FakeStorage();
		StorageObjectKey key = keyPolicy.create(USER_ID, MediaPurpose.MAP_OVERLAY, GENERATED_ID, "image/png");
		storage.bytes = pngBytes(800, 600);
		storage.storedObject = storedObject(key, "image/png", "image/png", storage.bytes.length);
		FakeRepository repository = new FakeRepository();
		CreateMediaFileCommandHandler handler = new CreateMediaFileCommandHandler(
			storage, repository, (userId, type, resourceId) -> true,
			uploadPolicy, keyPolicy, TIME, intentMapper(key), IDS
		);

		MediaService service = new MediaService(
			handler, repository, storage, keyPolicy, mock(LinkedMediaResourceAuthorizer.class),
			uploadPolicy, mock(MediaUploadIntentMapper.class), TIME
		);
		MediaFileMetadata result = service.createMediaFile(new CreateMediaFileCommand(
			USER_ID, key.value(), URI.create("https://untrusted.example/file.png"), "image/png", storage.bytes.length,
			800, 600, null, null
		));

		assertThat(result.publicUrl()).isNull();
		assertThat(result.status()).isEqualTo("ACTIVE");
		assertThat(repository.saved).isEqualTo(result);
	}

	@Test
	void rejectsMetadataThatDoesNotMatchStoredObject() {
		FakeStorage storage = new FakeStorage();
		StorageObjectKey key = keyPolicy.create(USER_ID, MediaPurpose.COMMUNITY_POST, GENERATED_ID, "image/jpeg");
		storage.storedObject = storedObject(key, "image/jpeg", "image/png", 2048L);
		FakeRepository repository = new FakeRepository();
		CreateMediaFileCommandHandler handler = new CreateMediaFileCommandHandler(
			storage, repository, (userId, type, resourceId) -> true,
			uploadPolicy, keyPolicy, TIME, intentMapper(key), IDS
		);

		assertThatThrownBy(() -> handler.handle(new CreateMediaFileCommand(
			USER_ID, key.value(), null, "image/jpeg", 2048L, null, null, null, null
		))).isInstanceOfSatisfying(BusinessException.class, exception ->
			assertThat(exception.errorCode()).isEqualTo(ErrorCode.MEDIA_METADATA_MISMATCH));
		assertThat(repository.saved).isNull();
	}

	@Test
	void rejectsForbiddenResourceLink() {
		FakeStorage storage = new FakeStorage();
		StorageObjectKey key = keyPolicy.create(USER_ID, MediaPurpose.COMMUNITY_POST, GENERATED_ID, "image/jpeg");
		storage.storedObject = storedObject(key, "image/jpeg", "image/jpeg", 2048L);
		CreateMediaFileCommandHandler handler = new CreateMediaFileCommandHandler(
			storage, new FakeRepository(), (userId, type, resourceId) -> false,
			uploadPolicy, keyPolicy, TIME, intentMapper(key), IDS
		);

		assertThatThrownBy(() -> handler.handle(new CreateMediaFileCommand(
			USER_ID, key.value(), null, "image/jpeg", 2048L, null, null,
			"COMMUNITY_POST", UUID.randomUUID()
		))).isInstanceOfSatisfying(BusinessException.class, exception ->
			assertThat(exception.errorCode()).isEqualTo(ErrorCode.MEDIA_LINK_FORBIDDEN));
	}

	@Test
	void sanitizesMapOverlayBeforeRegisteringMetadata() throws IOException {
		FakeStorage storage = new FakeStorage();
		StorageObjectKey key = keyPolicy.create(USER_ID, MediaPurpose.MAP_OVERLAY, GENERATED_ID, "image/png");
		storage.bytes = pngBytes(320, 180);
		storage.storedObject = new StoredObject(
			new StorageObjectMetadata(
				"soomgil-media", key, "image/png", storage.bytes.length, "sha256:test",
				URI.create("https://cdn.example.com/" + key.value())
			),
			"image/png",
			320,
			180
		);
		FakeRepository repository = new FakeRepository();
		CreateMediaFileCommandHandler handler = new CreateMediaFileCommandHandler(
			storage, repository, (userId, type, resourceId) -> true,
			uploadPolicy, keyPolicy, TIME, intentMapper(key), IDS
		);
		UUID tripId = UUID.randomUUID();

		MediaFileMetadata result = handler.handle(new CreateMediaFileCommand(
			USER_ID, key.value(), null, "image/png", storage.bytes.length,
			320, 180, "TRIP", tripId
		));

		assertThat(storage.replaced).isTrue();
		assertThat(result.mimeType()).isEqualTo("image/png");
		assertThat(result.byteSize()).isEqualTo(storage.bytes.length);
		assertThat(result.width()).isEqualTo(320);
		assertThat(result.height()).isEqualTo(180);
		assertThat(result.linkedResourceId()).isEqualTo(tripId);
	}

	@Test
	void softDeletesOwnedMediaAndSchedulesPurgeAfterSevenDays() {
		FakeRepository repository = new FakeRepository();
		repository.found = metadata(USER_ID, "ACTIVE");
		MediaService service = mediaService(new FakeStorage(), repository);

		service.deleteMediaFile(USER_ID, GENERATED_ID);

		assertThat(repository.deletedAt).isEqualTo(NOW);
		assertThat(repository.purgeAfter).isEqualTo(NOW.plusSeconds(7 * 24 * 60 * 60L));
	}

	@Test
	void rejectsDeleteByNonOwner() {
		FakeRepository repository = new FakeRepository();
		repository.found = metadata(OTHER_USER_ID, "ACTIVE");
		MediaService service = mediaService(new FakeStorage(), repository);

		assertThatThrownBy(() -> service.deleteMediaFile(USER_ID, GENERATED_ID))
			.isInstanceOfSatisfying(BusinessException.class, exception ->
				assertThat(exception.errorCode()).isEqualTo(ErrorCode.MEDIA_OWNER_REQUIRED));
	}

	private MediaService mediaService(FakeStorage storage, FakeRepository repository) {
		return new MediaService(
			mock(CreateMediaFileCommandHandler.class), repository, storage, keyPolicy,
			mock(LinkedMediaResourceAuthorizer.class), uploadPolicy, mock(MediaUploadIntentMapper.class), TIME
		);
	}

	private StoredObject storedObject(
		StorageObjectKey key,
		String declaredType,
		String detectedType,
		long size
	) {
		return new StoredObject(
			new StorageObjectMetadata(
				"soomgil-media", key, declaredType, size, "sha256:test",
				URI.create("https://cdn.example.com/" + key.value())
			),
			detectedType,
			800,
			600
		);
	}

	private MediaFileMetadata metadata(UUID ownerId, String status) {
		return new MediaFileMetadata(
			GENERATED_ID, ownerId, "S3_COMPATIBLE", "soomgil-media",
			new StorageObjectKey("media/" + ownerId + "/profile-image/file.jpg"),
			URI.create("https://cdn.example.com/file.jpg"), "image/jpeg", 1024L,
			100, 100, null, null, status,
			OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC), null, null
		);
	}

	private byte[] pngBytes(int width, int height) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private MediaUploadIntentMapper intentMapper(StorageObjectKey key) {
		MediaUploadIntentMapper mapper = mock(MediaUploadIntentMapper.class);
		when(mapper.findPendingOwned(USER_ID, key.value())).thenReturn(new MediaUploadIntentRow(
			GENERATED_ID, USER_ID, key.value(), "PENDING", null,
			OffsetDateTime.ofInstant(NOW.plusSeconds(86400), ZoneOffset.UTC),
			OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC), null
		));
		return mapper;
	}

	private static final class FakeStorage implements ObjectStorageGateway {
		private StorageUploadRequest uploadRequest;
		private StoredObject storedObject;
		private byte[] bytes;
		private boolean replaced;

		@Override
		public PresignedStorageUpload presignUpload(StorageUploadRequest request) {
			this.uploadRequest = request;
			return new PresignedStorageUpload(
				URI.create("https://storage.example.com/upload"), "PUT",
				Map.of("Content-Type", request.contentType()),
				OffsetDateTime.ofInstant(NOW.plusSeconds(600), ZoneOffset.UTC)
			);
		}

		@Override
		public PresignedStorageRead presignRead(StorageReadRequest request) {
			return new PresignedStorageRead(
				URI.create("https://storage.example.com/read"),
				OffsetDateTime.ofInstant(NOW.plusSeconds(request.validity().toSeconds()), ZoneOffset.UTC)
			);
		}

		@Override
		public StoredObject inspect(StorageObjectKey objectKey) {
			return storedObject;
		}

		@Override
		public byte[] read(StorageObjectKey objectKey) {
			return bytes;
		}

		@Override
		public void replace(StorageObjectKey objectKey, byte[] bytes, String contentType) {
			this.bytes = bytes;
			this.replaced = true;
			this.storedObject = new StoredObject(
				new StorageObjectMetadata(
					"soomgil-media", objectKey, contentType, bytes.length, "sha256:sanitized",
					URI.create("https://cdn.example.com/" + objectKey.value())
				),
				contentType,
				storedObject.width(),
				storedObject.height()
			);
		}

		@Override
		public void delete(StorageObjectKey objectKey) {
		}
	}

	private static final class FakeRepository implements MediaFileRepository {
		private MediaFileMetadata saved;
		private MediaFileMetadata found;
		private Instant deletedAt;
		private Instant purgeAfter;

		@Override
		public void save(MediaFileMetadata mediaFile) {
			this.saved = mediaFile;
		}

		@Override
		public MediaFileMetadata findById(UUID mediaFileId) {
			return found;
		}

		@Override
		public boolean markDeleted(UUID mediaFileId, Instant deletedAt, Instant purgeAfter) {
			this.deletedAt = deletedAt;
			this.purgeAfter = purgeAfter;
			return true;
		}
	}
}
