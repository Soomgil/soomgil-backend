package com.soomgil.community.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShareTokenServiceTest {

	@Test
	void shareUrlOpensStoryOnConfiguredWebApp() {
		UUID postId = UUID.fromString("10000000-0000-0000-0000-000000000001");

		assertThat(new ShareTokenService("https://soomgil.me/").shareUrl(postId, "raw_token"))
			.hasToString("https://soomgil.me/community?story=" + postId + "&share=raw_token");
	}
}
