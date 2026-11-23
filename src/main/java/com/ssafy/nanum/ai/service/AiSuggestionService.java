package com.ssafy.nanum.ai.service;

import com.ssafy.nanum.ai.client.ClaudeClient;
import com.ssafy.nanum.ai.client.dto.SuggestionRequest;
import com.ssafy.nanum.ai.client.dto.SuggestionResult;
import com.ssafy.nanum.ai.dto.AiPostSuggestionResponse;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AiSuggestionService {

	private static final Logger log = LoggerFactory.getLogger(AiSuggestionService.class);

	private static final int MAX_IMAGE_COUNT = 5;
	private static final long MAX_IMAGE_SIZE = 5L * 1024L * 1024L;
	private static final int AI_IMAGE_MAX_DIMENSION = 1024;
	private static final float AI_IMAGE_JPEG_QUALITY = 0.8f;
	private static final int MAX_KEYWORDS_LENGTH = 200;
	private static final int MAX_ITEM_NAME_LENGTH = 100;
	private static final int MAX_USED_PERIOD_LENGTH = 100;
	private static final int MAX_CONDITION_LENGTH = 50;
	private static final int MAX_DEFECTS_LENGTH = 300;
	private static final int MAX_ACCESSORIES_LENGTH = 300;
	private static final int MAX_PURCHASE_PRICE_LENGTH = 30;
	private static final int MAX_TRADE_METHOD_LENGTH = 150;
	private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

	private final ClaudeClient claudeClient;

	public AiSuggestionService(ClaudeClient claudeClient) {
		this.claudeClient = claudeClient;
	}

	public AiPostSuggestionResponse suggest(
		Long memberId,
		List<MultipartFile> images,
		String keywords,
		String itemName,
		String usedPeriod,
		String condition,
		String defects,
		String accessories,
		String purchasePrice,
		String tradeMethod
	) {
		validate(images, keywords);
		SuggestionRequest request = new SuggestionRequest(
			images.stream()
				.map(this::toImagePart)
				.toList(),
			normalize(keywords, MAX_KEYWORDS_LENGTH),
			new SuggestionRequest.Details(
				normalize(itemName, MAX_ITEM_NAME_LENGTH),
				normalize(usedPeriod, MAX_USED_PERIOD_LENGTH),
				normalize(condition, MAX_CONDITION_LENGTH),
				normalize(defects, MAX_DEFECTS_LENGTH),
				normalize(accessories, MAX_ACCESSORIES_LENGTH),
				normalize(purchasePrice, MAX_PURCHASE_PRICE_LENGTH),
				normalize(tradeMethod, MAX_TRADE_METHOD_LENGTH)
			)
		);
		return AiPostSuggestionResponse.from(sanitize(claudeClient.suggest(request)));
	}

	private void validate(List<MultipartFile> images, String keywords) {
		if (images == null || images.isEmpty()) {
			throw new BusinessException(ErrorCode.AI_IMAGE_REQUIRED);
		}
		if (images.size() > MAX_IMAGE_COUNT) {
			throw new BusinessException(ErrorCode.AI_IMAGE_TOO_MANY);
		}
		if (keywords != null && keywords.length() > MAX_KEYWORDS_LENGTH) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "키워드는 200자 이하로 입력해 주세요.", "keywords");
		}
		for (MultipartFile image : images) {
			validateImage(image);
		}
	}

	private void validateImage(MultipartFile image) {
		if (image == null || image.isEmpty()) {
			throw new BusinessException(ErrorCode.AI_IMAGE_REQUIRED);
		}
		if (!ALLOWED_IMAGE_TYPES.contains(image.getContentType())) {
			throw new BusinessException(ErrorCode.INVALID_IMAGE_TYPE);
		}
		if (image.getSize() > MAX_IMAGE_SIZE) {
			throw new BusinessException(ErrorCode.AI_IMAGE_TOO_LARGE);
		}
	}

	private SuggestionRequest.ImagePart toImagePart(MultipartFile image) {
		try {
			byte[] originalBytes = image.getBytes();
			BufferedImage source = ImageIO.read(new ByteArrayInputStream(originalBytes));
			if (source == null) {
				log.warn("AI image decode failed. Falling back to original bytes. mediaType={}", image.getContentType());
				return new SuggestionRequest.ImagePart(
					image.getContentType(),
					Base64.getEncoder().encodeToString(originalBytes)
				);
			}
			byte[] jpegBytes = encodeJpeg(resizeForAi(source));
			return new SuggestionRequest.ImagePart("image/jpeg", Base64.getEncoder().encodeToString(jpegBytes));
		} catch (IOException exception) {
			throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
		}
	}

	private BufferedImage resizeForAi(BufferedImage source) {
		int sourceWidth = source.getWidth();
		int sourceHeight = source.getHeight();
		double scale = Math.min(1.0, AI_IMAGE_MAX_DIMENSION / (double) Math.max(sourceWidth, sourceHeight));
		int targetWidth = Math.max(1, (int) Math.round(sourceWidth * scale));
		int targetHeight = Math.max(1, (int) Math.round(sourceHeight * scale));

		BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = target.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			graphics.setColor(Color.WHITE);
			graphics.fillRect(0, 0, targetWidth, targetHeight);
			graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
		} finally {
			graphics.dispose();
		}
		return target;
	}

	private byte[] encodeJpeg(BufferedImage image) throws IOException {
		Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
		if (!writers.hasNext()) {
			throw new IOException("JPEG writer is not available");
		}
		ImageWriter writer = writers.next();
		try (ByteArrayOutputStream output = new ByteArrayOutputStream();
			 ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
			writer.setOutput(imageOutput);
			ImageWriteParam params = writer.getDefaultWriteParam();
			if (params.canWriteCompressed()) {
				params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
				params.setCompressionQuality(AI_IMAGE_JPEG_QUALITY);
			}
			writer.write(null, new IIOImage(image, null, null), params);
			return output.toByteArray();
		} finally {
			writer.dispose();
		}
	}

	private SuggestionResult sanitize(SuggestionResult result) {
		String tradeType = validTradeType(result.tradeType());
		Long[] prices = normalizePrices(result.suggestedStartPrice(), result.suggestedBuyNowPrice(), tradeType);
		return new SuggestionResult(
			defaultText(result.title(), "상품 등록 초안"),
			defaultText(result.description(), "사진과 키워드를 참고해 상품 설명을 작성해 주세요."),
			defaultText(result.category(), "기타"),
			tradeType,
			prices[0],
			prices[1],
			result.tags() == null ? List.of() : result.tags().stream().limit(5).toList(),
			defaultText(result.model(), "unknown"),
			result.generated()
		);
	}

	private Long[] normalizePrices(Long start, Long buyNow, String tradeType) {
		if ("DONATION".equals(tradeType)) {
			return new Long[] { null, null };
		}
		Long normalizedStart = roundPrice(positiveOrNull(start));
		Long normalizedBuyNow = roundPrice(positiveOrNull(buyNow));
		if (normalizedStart != null && normalizedBuyNow != null) {
			if (normalizedBuyNow <= normalizedStart || normalizedBuyNow < Math.ceil(normalizedStart * 1.2)) {
				normalizedBuyNow = null;
			}
		}
		return new Long[] { normalizedStart, normalizedBuyNow };
	}

	private Long positiveOrNull(Long value) {
		return value == null || value <= 0 ? null : value;
	}

	private Long roundPrice(Long value) {
		if (value == null) {
			return null;
		}
		long unit = value >= 100_000L ? 1_000L : 100L;
		long rounded = Math.round(value / (double) unit) * unit;
		return rounded <= 0 ? null : rounded;
	}

	private String validTradeType(String tradeType) {
		if ("DONATION".equals(tradeType) || "AUCTION".equals(tradeType)) {
			return tradeType;
		}
		return "AUCTION";
	}

	private String defaultText(String value, String defaultValue) {
		return value == null || value.isBlank() ? defaultValue : value.trim();
	}

	private String normalize(String value, int maxLength) {
		if (value == null || value.isBlank()) {
			return "";
		}
		String normalized = value.trim();
		return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
	}
}
