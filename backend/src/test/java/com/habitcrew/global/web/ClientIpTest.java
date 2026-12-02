package com.habitcrew.global.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpTest {

    private static final String PROXY = "10.0.0.5";

    @Test
    @DisplayName("프록시가 없으면(로컬) 접속한 주소를 그대로 쓴다")
    void noProxy() {
        assertThat(ClientIp.resolve(PROXY, "1.1.1.1", 0)).isEqualTo(PROXY);
    }

    @Test
    @DisplayName("Vercel → Render: 오른쪽에서 두 번째가 사용자 IP")
    void twoHops() {
        // Vercel이 사용자 IP를, Render가 Vercel IP를 붙인다
        assertThat(ClientIp.resolve(PROXY, "203.0.113.7, 76.76.21.1", 2)).isEqualTo("203.0.113.7");
    }

    @Test
    @DisplayName("사용자가 X-Forwarded-For를 꾸며 보내도 왼쪽에 붙은 가짜 값은 쓰지 않는다")
    void spoofed() {
        assertThat(ClientIp.resolve(PROXY, "6.6.6.6, 203.0.113.7, 76.76.21.1", 2)).isEqualTo("203.0.113.7");
    }

    @Test
    @DisplayName("프록시를 덜 거쳐 온 요청이나 헤더가 없으면 있는 값으로 대신한다")
    void shortOrMissing() {
        assertThat(ClientIp.resolve(PROXY, "203.0.113.7", 2)).isEqualTo("203.0.113.7");
        assertThat(ClientIp.resolve(PROXY, null, 2)).isEqualTo(PROXY);
        assertThat(ClientIp.resolve(PROXY, " ", 2)).isEqualTo(PROXY);
    }
}
