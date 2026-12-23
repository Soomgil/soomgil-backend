package com.soomgil.media.application.service;

import com.soomgil.common.id.Ids;
import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.global.storage.ObjectStorageGateway;
import com.soomgil.global.storage.PresignedStorageUpload;
import com.soomgil.global.storage.StorageObjectKey;
import com.soomgil.global.storage.StorageUploadRequest;
import com.soomgil.media.application.command.dto.CreateMediaFileCommand;
import com.soomgil.media.application.command.dto.CreateUploadUrlCommand;
import com.soomgil.media.application.command.dto.UploadUrlView;
import com.soomgil.media.application.command.handler.CreateMediaFileCommandHandler;
import com.soomgil.media.application.port.LinkedMediaResourceAuthorizer;
import com.soomgil.media.application.port.MediaFileRepository;
import com.soomgil.media.domain.model.MediaFileMetadata;
import com.soomgil.media.domain.model.MediaPurpose;
import com.soomgil.media.domain.policy.MediaObjectKeyPolicy;
import com.soomgil.media.domain.policy.MediaUploadPolicy;
import com.soomgil.media.infrastructure.persistence.mapper.MediaUploadIntentMapper;
import com.soomgil.media.infrastructure.persistence.row.MediaUploadIntentRow;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 미디어 업로드, 등록, 조회와 삭제를 처리하는 애플리케이션 서비스. */
@Service
public class MediaService {

	private static final Duration UPLOAD_VALIDITY = Duration.ofMinutes(10);
	private static final Duration INTENT_RETENTION = Duration.ofHours(24);
	private static final Duration PURGE_RETENTION = Duration.ofDays(7);

	private final CreateMediaFileCommandHandler createMediaFileHandler;
	private final MediaFileRepository repository;
	private final ObjectStorageGateway storage;
	private final MediaObjectKeyPolicy keyPolicy;
	private final LinkedMediaResourceAuthorizer resourceAuthorizer;
	private final MediaUploadPolicy uploadPolicy;
	private final MediaUploadIntentMapper uploadIntentMapper;
	private final TimeProvider timeProvider;

	public MediaService(
		CreateMediaFileCommandHandler createMediaFileHandler,
		MediaFileRepository repository,
		ObjectStorageGateway storage,
		MediaObjectKeyPolicy keyPolicy,
		LinkedMediaResourceAuthorizer resourceAuthorizer,
		MediaUploadPolicy uploadPolicy,
		MediaUploadIntentMapper uploadIntentMapper,
		TimeProvider timeProvider
	) {
		this.createMediaFileHandler = createMediaFileHandler;
		this.repository = repository;
		this.storage = storage;
		this.keyPolicy = keyPolicy;
		this.resourceAuthorizer = resourceAuthorizer;
		this.uploadPolicy = uploadPolicy;
		this.uploadIntentMapper = uploadIntentMapper;
		this.timeProvider = timeProvider;
	}

	/** 업로드 요청을 기록하고 10분간 유효한 사용자 소유의 서명 URL을 발급한다. */
	@Transactional
	public UploadUrlView createUploadUrl(CreateUploadUrlCommand command) {
		uploadPolicy.validate(command.purpose(), command.mimeType(), command.byteSize());
		UUID intentId = Ids.newUuid();
		StorageObjectKey key = keyPolicy.create(command.userId(), command.purpose(), intentId, command.mimeType());
		OffsetDateTime now = OffsetDateTime.ofInstant(timeProvider.now(), ZoneOffset.UTC);
		uploadIntentMapper.insert(new MediaUploadIntentRow(
			intentId, command.userId(), key.value(), "PENDING", null, now.plus(INTENT_RETENTION), now, null
		));
		PresignedStorageUpload upload = storage.presignUpload(new StorageUploadRequest(
			key, command.mimeType(), command.byteSize(), UPLOAD_VALIDITY
		));
		return new UploadUrlView(
			upload.uploadUrl(), upload.method(), key.value(), upload.headers(), upload.expiresAt()
		);
	}

	/** 실제 업로드와 연결 권한을 검증한 뒤 파일의 메타데이터를 등록한다. */
	public MediaFileMetadata createMediaFile(CreateMediaFileCommand command) {
		return createMediaFileHandler.handle(command);
	}

	/** 소유 파일을 논리 삭제하고 7일 후 물리 삭제를 예약한다. */
	@Transactional
	public void deleteMediaFile(UUID userId, UUID mediaFileId) {
		MediaFileMetadata mediaFile = repository.findById(mediaFileId);
		if (mediaFile == null) {
			throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Media file was not found.");
		}
		if (!mediaFile.ownerUserId().equals(userId)) {
			throw new BusinessException(ErrorCode.MEDIA_OWNER_REQUIRED);
		}
		if (!"ACTIVE".equals(mediaFile.status())) {
			return;
		}
		Instant deletedAt = timeProvider.now();
		if (!repository.markDeleted(mediaFileId, deletedAt, deletedAt.plus(PURGE_RETENTION))) {
			throw new BusinessException(ErrorCode.CONFLICT, "Media file state changed during deletion.");
		}
	}

	/**
	 * 공개 파일 또는 요청자가 접근할 수 있는 비공개 파일의 콘텐츠를 읽는다.
	 *
	 * @param mediaId 조회할 미디어 ID
	 * @param userId 인증된 사용자 ID. 비로그인 요청은 null
	 * @return 응답에 필요한 MIME 타입과 파일 바이트
	 */
	public MediaContent getContent(UUID mediaId, UUID userId) {
		MediaFileMetadata mediaFile = repository.findById(mediaId);
		if (mediaFile == null || !"ACTIVE".equals(mediaFile.status())) {
			throw new BusinessException(ErrorCode.OBJECT_NOT_FOUND);
		}
		// 기록 기능 폐지 전 사진이라도 공개 게시글이 참조하면 해당 게시글 사진으로 제공한다.
		if (mediaFile.objectKey().value().startsWith("media/" + mediaFile.ownerUserId() + "/trip-record/")) {
			if (!resourceAuthorizer.canLink(null, "PUBLISHED_MEDIA", mediaId)) {
				throw new BusinessException(ErrorCode.FORBIDDEN);
			}
		} else {
			MediaPurpose purpose = keyPolicy.requireOwnedPurpose(mediaFile.ownerUserId(), mediaFile.objectKey());
			if (!purpose.publicServingAllowed()) {
				if (userId == null) {
					throw new BusinessException(ErrorCode.UNAUTHORIZED);
				}
				boolean readableMapOverlay = purpose == MediaPurpose.MAP_OVERLAY
					&& "TRIP".equals(mediaFile.linkedResourceType())
					&& mediaFile.linkedResourceId() != null
					&& resourceAuthorizer.canLink(userId, "TRIP", mediaFile.linkedResourceId());
				if (!readableMapOverlay) {
					throw new BusinessException(ErrorCode.FORBIDDEN);
				}
			}
		}
		MediaType mediaType = MediaType.parseMediaType(mediaFile.mimeType());
		return new MediaContent(mediaType, storage.read(mediaFile.objectKey()));
	}

	/** 접근 검사를 통과한 미디어의 MIME 타입과 파일 바이트. */
	public record MediaContent(MediaType mediaType, byte[] bytes) {
	}
}
