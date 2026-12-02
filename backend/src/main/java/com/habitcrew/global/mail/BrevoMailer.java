package com.habitcrew.global.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Brevo의 HTTP API로 메일을 보낸다 (habitcrew.mail.provider=brevo).
 * 무료 호스팅(Render 무료 등)은 SMTP 포트를 막는 경우가 있어서, 일반 HTTPS(443)로 보낼 수 있게 둔 구현.
 * 보내는 주소(habitcrew.mail-from)는 Brevo에서 인증한 주소여야 한다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "habitcrew.mail.provider", havingValue = "brevo")
public class BrevoMailer implements Mailer {

    private final RestClient client;
    private final Sender from;

    public BrevoMailer(@Value("${habitcrew.mail.brevo-api-key}") String apiKey,
                       @Value("${habitcrew.mail-from}") String from,
                       @Value("${habitcrew.mail.brevo-url:https://api.brevo.com}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader("api-key", apiKey)
                .build();
        this.from = Sender.parse(from);
    }

    @Override
    public void send(String to, String subject, String text) {
        try {
            client.post().uri("/v3/smtp/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sender", Map.of("name", from.name(), "email", from.email()),
                            "to", List.of(Map.of("email", to)),
                            "subject", subject,
                            "textContent", text))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            // SmtpMailer와 같이: 메일은 비동기로 보내므로 실패해도 사용자 요청에는 영향이 없다. 원인만 남긴다
            log.warn("메일을 보내지 못했습니다(Brevo): to={}, 이유={}", to, e.getMessage());
        }
    }

    /** "이름 &lt;주소&gt;" 또는 "주소" */
    record Sender(String name, String email) {

        static Sender parse(String value) {
            int open = value.indexOf('<');
            int close = value.indexOf('>');
            if (open >= 0 && close > open) {
                String name = value.substring(0, open).strip();
                return new Sender(name.isEmpty() ? "HabitCrew" : name, value.substring(open + 1, close).strip());
            }
            return new Sender("HabitCrew", value.strip());
        }
    }
}
