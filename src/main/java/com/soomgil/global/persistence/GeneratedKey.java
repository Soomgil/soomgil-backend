package com.soomgil.global.persistence;

/** MySQL이 {@code AUTO_INCREMENT}로 만든 식별자를 MyBatis에서 돌려받는 그릇. */
public class GeneratedKey {

	private Long value;

	public Long getValue() {
		return value;
	}

	public void setValue(Long value) {
		this.value = value;
	}
}
