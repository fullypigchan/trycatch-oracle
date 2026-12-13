package com.app.trycatch.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.TimeUnit;

/**
 * 거의 바뀌지 않는 폰트·이미지는 브라우저 캐시를 길게(그 외 /css /js는 application.yaml의 1시간).
 * 사용자(한국) ↔ 서버(시드니) 왕복이 ~200ms라 페이지마다 정적 파일 재요청을 줄이는 효과가 크다.
 */
@Configuration
public class StaticResourceCacheConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/font/**")
                .addResourceLocations("classpath:/static/font/")
                .setCacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic());
        registry.addResourceHandler("/images/**")
                .addResourceLocations("classpath:/static/images/")
                .setCacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic());
    }
}
