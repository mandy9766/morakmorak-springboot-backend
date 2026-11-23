package com.ssafy.nanum.global.config;

import com.ssafy.nanum.global.config.properties.StorageProperties;
import com.ssafy.nanum.global.security.annotation.AuthMemberArgumentResolver;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

	private final AuthMemberArgumentResolver authMemberArgumentResolver;
	private final StorageProperties storageProperties;

	public WebMvcConfig(AuthMemberArgumentResolver authMemberArgumentResolver, StorageProperties storageProperties) {
		this.authMemberArgumentResolver = authMemberArgumentResolver;
		this.storageProperties = storageProperties;
	}

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/**")
			.allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
			.allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
			.allowedHeaders("*")
			.allowCredentials(true)
			.maxAge(3600);
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
		resolvers.add(authMemberArgumentResolver);
	}

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String uploadLocation = java.nio.file.Path.of(storageProperties.localBaseDir())
			.toAbsolutePath()
			.normalize()
			.toUri()
			.toString();
		if (!uploadLocation.endsWith("/")) {
			uploadLocation = uploadLocation + "/";
		}
		registry.addResourceHandler("/static/uploads/**")
			.addResourceLocations(uploadLocation);
	}
}
