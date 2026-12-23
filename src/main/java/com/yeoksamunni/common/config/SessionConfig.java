package com.yeoksamunni.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.jdbc.MySqlJdbcIndexedSessionRepositoryCustomizer;

@Configuration
public class SessionConfig {

    // 같은 세션에 같은 값을 동시에 저장해도 중복 키 오류가 나지 않게 (버튼을 두 번 누른 경우 등)
    @Bean
    public MySqlJdbcIndexedSessionRepositoryCustomizer sessionRepositoryCustomizer() {
        return new MySqlJdbcIndexedSessionRepositoryCustomizer();
    }
}
