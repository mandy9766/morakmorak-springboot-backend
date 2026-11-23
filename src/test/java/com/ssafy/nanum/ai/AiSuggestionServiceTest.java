package com.ssafy.nanum.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.nanum.ai.client.ClaudeClient;
import com.ssafy.nanum.ai.client.dto.SuggestionRequest;
import com.ssafy.nanum.ai.client.dto.SuggestionResult;
import com.ssafy.nanum.ai.service.AiSuggestionService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class AiSuggestionServiceTest {

	@Test
	void pngImageIsDownscaledAndReencodedAsJpegForAiPayload() throws Exception {
		CapturingClaudeClient client = new CapturingClaudeClient();
		AiSuggestionService service = new AiSuggestionService(client);
		byte[] source = pngBytes(1600, 900, false);

		service.suggest(1L, List.of(image("product.png", MediaType.IMAGE_PNG_VALUE, source)),
			null, "아이패드", null, null, null, null, null, null);

		SuggestionRequest.ImagePart part = client.request.images().get(0);
		byte[] decoded = Base64.getDecoder().decode(part.base64());
		BufferedImage jpeg = ImageIO.read(new ByteArrayInputStream(decoded));
		assertThat(part.mediaType()).isEqualTo(MediaType.IMAGE_JPEG_VALUE);
		assertThat(part.base64().length()).isLessThan(Base64.getEncoder().encodeToString(source).length());
		assertThat(Math.max(jpeg.getWidth(), jpeg.getHeight())).isLessThanOrEqualTo(1024);
	}

	@Test
	void transparentPngIsCompositedOnWhiteBackground() throws Exception {
		CapturingClaudeClient client = new CapturingClaudeClient();
		AiSuggestionService service = new AiSuggestionService(client);

		service.suggest(1L, List.of(image("transparent.png", MediaType.IMAGE_PNG_VALUE, pngBytes(32, 32, true))),
			null, "투명 이미지", null, null, null, null, null, null);

		byte[] decoded = Base64.getDecoder().decode(client.request.images().get(0).base64());
		BufferedImage jpeg = ImageIO.read(new ByteArrayInputStream(decoded));
		Color topLeft = new Color(jpeg.getRGB(0, 0));
		assertThat(topLeft.getRed()).isGreaterThan(240);
		assertThat(topLeft.getGreen()).isGreaterThan(240);
		assertThat(topLeft.getBlue()).isGreaterThan(240);
	}

	@Test
	void unsupportedButAllowedImageFallsBackToOriginalPayload() {
		CapturingClaudeClient client = new CapturingClaudeClient();
		AiSuggestionService service = new AiSuggestionService(client);
		byte[] source = "not-decodable-webp".getBytes();

		service.suggest(1L, List.of(image("product.webp", "image/webp", source)),
			null, "webp", null, null, null, null, null, null);

		SuggestionRequest.ImagePart part = client.request.images().get(0);
		assertThat(part.mediaType()).isEqualTo("image/webp");
		assertThat(Base64.getDecoder().decode(part.base64())).isEqualTo(source);
	}

	private MockMultipartFile image(String fileName, String contentType, byte[] bytes) {
		return new MockMultipartFile("images", fileName, contentType, bytes);
	}

	private byte[] pngBytes(int width, int height, boolean transparent) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try {
			if (!transparent) {
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) {
						int r = (x * 37 + y * 11) & 0xff;
						int g = (x * 17 + y * 23) & 0xff;
						int b = (x * 7 + y * 41) & 0xff;
						image.setRGB(x, y, new Color(r, g, b).getRGB());
					}
				}
			} else {
				graphics.setComposite(java.awt.AlphaComposite.Clear);
				graphics.fillRect(0, 0, width, height);
				graphics.setComposite(java.awt.AlphaComposite.SrcOver);
				graphics.setColor(new Color(24, 80, 180, 180));
				graphics.fillOval(8, 8, 16, 16);
			}
		} finally {
			graphics.dispose();
		}
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private static class CapturingClaudeClient implements ClaudeClient {
		private SuggestionRequest request;

		@Override
		public SuggestionResult suggest(SuggestionRequest request) {
			this.request = request;
			return new SuggestionResult(
				"AI 초안",
				"설명",
				"기타",
				"AUCTION",
				null,
				null,
				List.of(),
				"test",
				true
			);
		}
	}
}
