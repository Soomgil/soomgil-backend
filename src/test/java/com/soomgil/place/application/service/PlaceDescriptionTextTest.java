package com.soomgil.place.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlaceDescriptionTextTest {

	@Test
	void removesHtmlTagsAndKeepsLineBreaks() {
		assertThat(PlaceDescriptionText.clean("자료가 된다.<strong>[창경궁 대온실] </strong>대한제국<br />온실<BR>이다.&nbsp;&lt;세한도&gt;"))
			.isEqualTo("자료가 된다. [창경궁 대온실] 대한제국\n온실\n이다. <세한도>");
		assertThat(PlaceDescriptionText.clean("<a href=\"https://example.org\" target=\"_blank\">누리집</a>에서 <b>예약</b>한다."))
			.isEqualTo("누리집에서 예약한다.");
	}

	@Test
	void keepsTitlesWrittenInAngleBrackets() {
		String text = "영화 <기생충>, 드라마 <응답하라 1994>와 <TALK X TODAY>, <I Am Home>의 배경이다.";
		assertThat(PlaceDescriptionText.clean(text)).isEqualTo(text);
	}

	@Test
	void returnsNullWhenNothingIsLeft() {
		assertThat(PlaceDescriptionText.clean(null)).isNull();
		assertThat(PlaceDescriptionText.clean(" <br> ")).isNull();
	}
}
