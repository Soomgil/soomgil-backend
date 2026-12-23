package com.soomgil.community.application.service;

import com.soomgil.community.api.dto.ReportReason;
import com.soomgil.community.infrastructure.persistence.mapper.ReportReasonMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 활성 신고 사유 목록을 조회한다.
 *
 * <p>{@code sort_order} 오름차순으로 정렬된 활성({@code is_active=true}) 사유만 반환한다.
 */
@Service
@Transactional(readOnly = true)
public class ReportQueryService {

	private final ReportReasonMapper reasonMapper;
	private final CommunityReportAssembler assembler;

	public ReportQueryService(
		ReportReasonMapper reasonMapper,
		CommunityReportAssembler assembler
	) {
		this.reasonMapper = reasonMapper;
		this.assembler = assembler;
	}

	public List<ReportReason> listReasons() {
		return reasonMapper.findAllActive().stream()
			.map(assembler::toReason)
			.toList();
	}
}
