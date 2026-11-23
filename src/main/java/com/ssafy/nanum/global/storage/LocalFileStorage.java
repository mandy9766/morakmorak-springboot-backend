package com.ssafy.nanum.global.storage;

import com.ssafy.nanum.global.config.properties.StorageProperties;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class LocalFileStorage implements FileStorage {

	private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
	private static final int MAX_FILE_COUNT = 10;
	private static final String FIELD = "images";
	private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");
	private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
		"image/png",
		"image/jpeg",
		"image/webp"
	);
	private static final Map<String, String> EXTENSIONS = Map.of(
		"image/png", ".png",
		"image/jpeg", ".jpg",
		"image/webp", ".webp"
	);

	private final StorageProperties properties;
	private final Path baseDir;

	public LocalFileStorage(StorageProperties properties) {
		this.properties = properties;
		this.baseDir = Path.of(properties.localBaseDir()).toAbsolutePath().normalize();
		createDirectory(baseDir);
	}

	@Override
	public StoredFile store(MultipartFile file, String directory) {
		validate(file);

		String normalizedDirectory = normalizeDirectory(directory);
		String contentType = file.getContentType();
		String storedFileName = UUID.randomUUID() + EXTENSIONS.get(contentType);
		String month = YearMonth.now().format(MONTH_FORMATTER);
		String storedPath = toStoredPath(normalizedDirectory, month, storedFileName);
		Path target = resolveWithinBaseDir(storedPath);

		createDirectory(target.getParent());
		try (InputStream inputStream = file.getInputStream()) {
			Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "파일 저장에 실패했습니다.", FIELD);
		}

		return new StoredFile(
			file.getOriginalFilename(),
			storedFileName,
			storedPath,
			resolveUrl(storedPath),
			contentType,
			file.getSize()
		);
	}

	@Override
	public List<StoredFile> storeAll(List<MultipartFile> files, String directory) {
		if (files == null || files.isEmpty()) {
			throw invalid("업로드할 파일이 없습니다.");
		}
		if (files.size() > MAX_FILE_COUNT) {
			throw invalid("이미지는 최대 10장까지 업로드할 수 있습니다.");
		}
		return FileStorage.super.storeAll(files, directory);
	}

	@Override
	public void delete(String storedPath) {
		Path target = resolveWithinBaseDir(storedPath);
		try {
			Files.deleteIfExists(target);
		} catch (IOException exception) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "파일 삭제에 실패했습니다.", FIELD);
		}
	}

	@Override
	public String resolveUrl(String storedPath) {
		String publicBaseUrl = properties.publicBaseUrl();
		if (!StringUtils.hasText(publicBaseUrl)) {
			return normalizeSeparator(storedPath);
		}
		return trimTrailingSlash(publicBaseUrl) + "/" + normalizeSeparator(storedPath);
	}

	public Path getBaseDir() {
		return baseDir;
	}

	private void validate(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw invalid("업로드할 파일이 없습니다.");
		}
		if (file.getSize() > MAX_FILE_SIZE) {
			throw invalid("이미지는 파일당 최대 5MB까지 업로드할 수 있습니다.");
		}
		if (!ALLOWED_CONTENT_TYPES.contains(file.getContentType())) {
			throw invalid("지원하지 않는 이미지 형식입니다.");
		}
	}

	private String normalizeDirectory(String directory) {
		if (!StringUtils.hasText(directory)) {
			return "";
		}
		String normalized = normalizeSeparator(directory).toLowerCase(Locale.ROOT);
		if (normalized.startsWith("/") || normalized.contains("..")) {
			throw invalid("파일 저장 경로가 올바르지 않습니다.");
		}
		return trimSlashes(normalized);
	}

	private String toStoredPath(String directory, String month, String storedFileName) {
		if (!StringUtils.hasText(directory)) {
			return month + "/" + storedFileName;
		}
		return directory + "/" + month + "/" + storedFileName;
	}

	private Path resolveWithinBaseDir(String storedPath) {
		String normalizedPath = normalizeSeparator(storedPath);
		if (normalizedPath.startsWith("/") || normalizedPath.contains("..")) {
			throw invalid("파일 경로가 올바르지 않습니다.");
		}
		Path resolved = baseDir.resolve(normalizedPath).normalize();
		if (!resolved.startsWith(baseDir)) {
			throw invalid("파일 경로가 올바르지 않습니다.");
		}
		return resolved;
	}

	private void createDirectory(Path directory) {
		try {
			Files.createDirectories(directory);
		} catch (IOException exception) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "파일 저장 디렉토리 생성에 실패했습니다.", FIELD);
		}
	}

	private BusinessException invalid(String message) {
		return new BusinessException(ErrorCode.VALIDATION_FAILED, message, FIELD);
	}

	private String normalizeSeparator(String value) {
		return value.replace("\\", "/");
	}

	private String trimTrailingSlash(String value) {
		return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
	}

	private String trimSlashes(String value) {
		String result = value;
		while (result.startsWith("/")) {
			result = result.substring(1);
		}
		while (result.endsWith("/")) {
			result = result.substring(0, result.length() - 1);
		}
		return result;
	}
}
