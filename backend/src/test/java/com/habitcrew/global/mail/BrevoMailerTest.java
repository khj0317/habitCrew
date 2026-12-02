package com.habitcrew.global.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BrevoMailerTest {

    @Test
    @DisplayName("보내는 주소 설정을 이름과 주소로 나눈다")
    void parseSender() {
        assertThat(BrevoMailer.Sender.parse("HabitCrew <me@example.com>"))
                .isEqualTo(new BrevoMailer.Sender("HabitCrew", "me@example.com"));
        assertThat(BrevoMailer.Sender.parse("me@example.com"))
                .isEqualTo(new BrevoMailer.Sender("HabitCrew", "me@example.com"));
        assertThat(BrevoMailer.Sender.parse(" <me@example.com>"))
                .isEqualTo(new BrevoMailer.Sender("HabitCrew", "me@example.com"));
    }
}
