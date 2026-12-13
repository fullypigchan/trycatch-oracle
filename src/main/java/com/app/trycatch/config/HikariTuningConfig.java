package com.app.trycatch.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HikariCP는 커넥션을 빌려줄 때 마지막 사용 후 500ms가 지났으면 isValid()(=COM_PING)로 검사한다.
 * DB 왕복이 ~120ms라 요청마다 핑 1번이 그대로 지연이 된다.
 * 최근 30초 안에 쓴 커넥션은 검사를 생략한다(유휴 커넥션은 hikari.keepalive-time이 주기적으로 검사).
 * 값은 풀 생성 시점(HikariPool 생성자)에 읽히므로 빈 생성 전에 시스템 프로퍼티로 설정한다.
 * JAVA_OPTS에 -Dcom.zaxxer.hikari.aliveBypassWindowMs=... 가 있으면 그 값을 우선한다.
 */
@Configuration
public class HikariTuningConfig {
    private static final String ALIVE_BYPASS = "com.zaxxer.hikari.aliveBypassWindowMs";

    @Bean
    public static BeanFactoryPostProcessor hikariAliveBypassWindow() {
        return beanFactory -> {
            if (System.getProperty(ALIVE_BYPASS) == null) {
                System.setProperty(ALIVE_BYPASS, "30000");
            }
        };
    }
}
