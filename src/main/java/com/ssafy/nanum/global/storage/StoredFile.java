package com.ssafy.nanum.global.storage;

public record StoredFile(
	String originalFileName,
	String storedFileName,
	String storedPath,
	String url,
	String contentType,
	long size
) {
}
