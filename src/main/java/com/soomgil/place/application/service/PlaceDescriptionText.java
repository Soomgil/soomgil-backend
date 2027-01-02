package com.soomgil.place.application.service;

import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/**
 * 관광공사 장소 설명에 섞인 HTML을 화면에 그대로 보여 줄 수 있는 글로 바꾼다.
 *
 * <p>설명에는 {@code <기생충>}처럼 꺾쇠로 감싼 작품 제목도 들어 있으므로 실제 HTML 태그만 지운다.</p>
 */
public final class PlaceDescriptionText {

	private static final String ATTRIBUTES = "(?:\\s+[\\w-]+\\s*=[^<>]*)?\\s*/?>";
	private static final Pattern LINE_BREAK = Pattern.compile("(?i)<br" + ATTRIBUTES + "|</(?:p|div|li|h[1-6])\\s*>");
	private static final String TAG_NAME = "(?:p|div|span|strong|b|i|em|u|a|font|small|sup|sub|ul|ol|li|h[1-6]|img|table|tbody|tr|td|th)";
	private static final Pattern OPENING_TAG = Pattern.compile("(?i)<" + TAG_NAME + ATTRIBUTES);
	private static final Pattern CLOSING_TAG = Pattern.compile("(?i)</" + TAG_NAME + "\\s*>");

	private PlaceDescriptionText() {
	}

	/**
	 * HTML 태그와 특수 문자 표기를 지우고 줄바꿈은 살린다.
	 *
	 * @param value 관광공사 원문 설명
	 * @return 태그가 없는 설명. 원문이 없거나 남는 글이 없으면 {@code null}
	 */
	public static String clean(String value) {
		if (value == null) {
			return null;
		}
		String text = LINE_BREAK.matcher(value).replaceAll("\n");
		text = OPENING_TAG.matcher(text).replaceAll(" ");
		text = CLOSING_TAG.matcher(text).replaceAll("");
		text = HtmlUtils.htmlUnescape(text)
			.replaceAll("[ \\t\\u00a0]+", " ")
			.replaceAll(" ?\\R ?", "\n")
			.replaceAll("\n{3,}", "\n\n")
			.strip();
		return text.isEmpty() ? null : text;
	}
}
