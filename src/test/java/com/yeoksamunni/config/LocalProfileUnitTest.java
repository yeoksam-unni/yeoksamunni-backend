package com.yeoksamunni.config;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로필은 이메일 인증을 건너뛰는 API를 켜므로, 배포와 시작 스크립트에서 켜지면 안 됨
class LocalProfileUnitTest {

    // SPRING_PROFILES_ACTIVE, spring.profiles.active/include/default, spring-boot.run.profiles, pom의 <profiles>
    private static final Pattern PROFILE = Pattern.compile(
            "(?i)spring[._-]?profiles|spring-boot\\.run\\.profiles|<profiles?>|^\\s*profiles:\\s*$|setAdditionalProfiles");

    @Test
    void 배포와_시작_스크립트_어디에서도_프로필을_켜지_않는다() throws IOException {
        List<Path> files = files();
        assertThat(files).extracting(Path::toString).contains(
                "deploy/docker-compose.yml", "deploy/.env.example", "deploy/ai.Dockerfile", "Dockerfile", "docker-compose.yml",
                "scripts/start.command", "scripts/start.ps1", "scripts/start.bat", "pom.xml",
                "src/main/resources/application.yml");
        for (Path file : files) {
            assertThat(Files.readAllLines(file)).as(file.toString())
                    .noneMatch(line -> PROFILE.matcher(line).find());
        }
    }

    // 배포 .env에 넣어도 app 컨테이너로 넘어가지 않게, 환경변수는 하나씩 적은 것만 넘김
    @Test
    @SuppressWarnings("unchecked")
    void 배포_compose는_적어둔_환경변수만_넘기고_caddy_주소만_믿는다() throws IOException {
        Map<String, Object> compose = new Yaml().load(Files.readString(Path.of("deploy/docker-compose.yml")));
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) compose.get("services");
        Map<String, Object> app = services.get("app");
        Map<String, Object> env = (Map<String, Object>) app.get("environment");

        assertThat(app).doesNotContainKeys("env_file", "command", "entrypoint", "ports");
        assertThat(env).containsEntry("SERVER_SERVLET_SESSION_COOKIE_SECURE", "true")
                .containsEntry("SERVER_FORWARD_HEADERS_STRATEGY", "native");

        Map<String, Map<String, String>> networks = (Map<String, Map<String, String>>) services.get("caddy").get("networks");
        String caddy = networks.get("default").get("ipv4_address");
        assertThat(env.get("SERVER_TOMCAT_REMOTEIP_INTERNALPROXIES")).isEqualTo(caddy.replace(".", "\\."));
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> deploy = Files.list(Path.of("deploy"));
             Stream<Path> scripts = Files.list(Path.of("scripts"));
             Stream<Path> resources = Files.list(Path.of("src/main/resources"))) {
            return Stream.of(deploy, scripts, resources.filter(p -> p.getFileName().toString().startsWith("application")),
                            Stream.of("Dockerfile", "docker-compose.yml", "pom.xml").map(Path::of))
                    .flatMap(s -> s)
                    .filter(Files::isRegularFile)
                    .filter(p -> !p.toString().endsWith(".md") && !p.getFileName().toString().equals(".DS_Store"))
                    .toList();
        }
    }
}
