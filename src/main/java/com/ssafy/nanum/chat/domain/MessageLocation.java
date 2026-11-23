package com.ssafy.nanum.chat.domain;

import java.math.BigDecimal;

public class MessageLocation {

	private Long messageId;
	private String name;
	private String address;
	private BigDecimal latitude;
	private BigDecimal longitude;
	private String provider;
	private String placeId;

	public MessageLocation() {
	}

	public MessageLocation(
		String name,
		String address,
		BigDecimal latitude,
		BigDecimal longitude,
		String provider,
		String placeId
	) {
		this.name = name;
		this.address = address;
		this.latitude = latitude;
		this.longitude = longitude;
		this.provider = provider;
		this.placeId = placeId;
	}

	public Long getMessageId() {
		return messageId;
	}

	public void setMessageId(Long messageId) {
		this.messageId = messageId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public BigDecimal getLatitude() {
		return latitude;
	}

	public void setLatitude(BigDecimal latitude) {
		this.latitude = latitude;
	}

	public BigDecimal getLongitude() {
		return longitude;
	}

	public void setLongitude(BigDecimal longitude) {
		this.longitude = longitude;
	}

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public String getPlaceId() {
		return placeId;
	}

	public void setPlaceId(String placeId) {
		this.placeId = placeId;
	}
}
