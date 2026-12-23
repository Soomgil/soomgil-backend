package com.soomgil.media.api;

import com.soomgil.common.api.ApiControllerSupport;
import com.soomgil.common.id.Ids;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.media.api.dto.CreateMediaFileRequest;
import com.soomgil.media.api.dto.CreateUploadUrlRequest;
import com.soomgil.media.api.dto.MediaFile;
import com.soomgil.media.api.dto.UploadUrlResponse;
import com.soomgil.media.application.command.dto.CreateMediaFileCommand;
import com.soomgil.media.application.command.dto.CreateUploadUrlCommand;
import com.soomgil.media.application.command.dto.UploadUrlView;
import com.soomgil.media.application.service.MediaService.MediaContent;
import com.soomgil.media.application.service.MediaService;
import com.soomgil.media.domain.model.MediaFileMetadata;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/media")
public class MediaController extends ApiControllerSupport {

	private final MediaService mediaService;

	public MediaController(MediaService mediaService) {
		this.mediaService = mediaService;
	}

	@GetMapping("/files/{mediaId}/content")
	public ResponseEntity<byte[]> getContent(@PathVariable UUID mediaId, Principal principal) {
		MediaContent content = mediaService.getContent(mediaId, findUserId(principal));
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noCache())
			.contentType(MediaType.parseMediaType(content.mimeType()))
			.body(content.bytes());
	}

	@PostMapping("/upload-urls")
	@ResponseStatus(HttpStatus.CREATED)
	public UploadUrlResponse createUploadUrl(
		@Valid @RequestBody CreateUploadUrlRequest request,
		Principal principal
	) {
		UploadUrlView result = mediaService.createUploadUrl(new CreateUploadUrlCommand(
			currentUserId(principal), request.fileName(), request.mimeType(), request.byteSize(), request.purpose()
		));
		return new UploadUrlResponse(
			result.uploadUrl(), result.method(), result.objectKey(), result.headers(), result.expiresAt()
		);
	}

	@PostMapping("/files")
	@ResponseStatus(HttpStatus.CREATED)
	public MediaFile createMediaFile(
		@Valid @RequestBody CreateMediaFileRequest request,
		Principal principal
	) {
		MediaFileMetadata result = mediaService.createMediaFile(new CreateMediaFileCommand(
			currentUserId(principal), request.objectKey(), request.publicUrl(), request.mimeType(), request.byteSize(),
			request.width(), request.height(), request.linkedResourceType(), request.linkedResourceId()
		));
		return toResponse(result);
	}

	@DeleteMapping("/files/{mediaId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteMediaFile(@PathVariable UUID mediaId, Principal principal) {
		mediaService.deleteMediaFile(currentUserId(principal), mediaId);
	}

	private MediaFile toResponse(MediaFileMetadata value) {
		return new MediaFile(
			value.id(), value.publicUrl(), null, null, value.mimeType(), value.byteSize(), value.width(), value.height(),
			value.status(), value.createdAt()
		);
	}

	private UUID currentUserId(Principal principal) {
		UUID userId = findUserId(principal);
		if (userId == null) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		return userId;
	}

	private UUID findUserId(Principal principal) {
		if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
			return null;
		}
		try {
			return Ids.parseUuid(principal.getName(), "currentUserId");
		}
		catch (IllegalArgumentException exception) {
			return null;
		}
	}
}
