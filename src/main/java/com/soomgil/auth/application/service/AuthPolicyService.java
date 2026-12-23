package com.soomgil.auth.application.service;

import com.soomgil.auth.api.dto.PolicyDocument;
import com.soomgil.auth.application.query.ListPoliciesQuery;
import com.soomgil.auth.domain.model.PolicyDocumentModel;
import com.soomgil.auth.infrastructure.persistence.PolicyDocumentMapper;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입에 적용하는 약관을 조회한다. */
@Service
public class AuthPolicyService {

	private final PolicyDocumentMapper policyDocumentMapper;

	public AuthPolicyService(
		PolicyDocumentMapper policyDocumentMapper
	) {
		this.policyDocumentMapper = policyDocumentMapper;
	}

	/**
	 * 약관 문서 목록을 조회한다.
	 */
	@Transactional(readOnly = true)
	public List<PolicyDocument> listPolicies(ListPoliciesQuery query) {
		return policyDocumentMapper.findAll(query.languageCode(), query.requiredOnly())
			.stream()
			.map(this::toDto)
			.toList();
	}

	private PolicyDocument toDto(PolicyDocumentModel model) {
		return new PolicyDocument(
			model.id(),
			model.policyCode(),
			model.version(),
			model.languageCode(),
			model.title(),
			model.contentUrl() != null ? java.net.URI.create(model.contentUrl()) : null,
			model.contentHash(),
			model.isRequired(),
			OffsetDateTime.ofInstant(model.publishedAt(), ZoneOffset.UTC)
		);
	}
}
