package com.ssafy.nanum.global.storage;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorage {

	StoredFile store(MultipartFile file, String directory);

	default List<StoredFile> storeAll(List<MultipartFile> files, String directory) {
		return files.stream()
			.map(file -> store(file, directory))
			.toList();
	}

	void delete(String storedPath);

	String resolveUrl(String storedPath);
}
