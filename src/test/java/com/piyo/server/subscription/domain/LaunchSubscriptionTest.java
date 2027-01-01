package com.piyo.server.subscription.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** 출시 알림의 필수 동의 정보와 보유 기한을 검증한다. */
class LaunchSubscriptionTest {
    private final LocalDateTime consent = LocalDateTime.of(2027, 1, 10, 12, 0);
    private final LocalDateTime expiry = consent.plusDays(1);

    /** 이메일과 문구 버전은 각각 공백만으로 채울 수 없다. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void requiresEmailAndConsentVersion(String blank) {
        assertThatIllegalArgumentException().isThrownBy(() -> new LaunchSubscription(blank, "v1", consent, expiry));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LaunchSubscription("piyo@example.com", blank, consent, expiry));
    }

    /** 동의 시각과 만료 시각이 모두 있어야 한다. */
    @Test
    void requiresBothTimestamps() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LaunchSubscription("piyo@example.com", "v1", null, expiry));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LaunchSubscription("piyo@example.com", "v1", consent, null));
    }

    /** 동의와 동시에 만료되거나 이미 만료된 신청을 거부한다. */
    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void rejectsExpiryAtOrBeforeConsent(int seconds) {
        assertThatIllegalArgumentException()
                .isThrownBy(
                        () -> new LaunchSubscription("piyo@example.com", "v1", consent, consent.plusSeconds(seconds)));
    }

    /** 만료 시각이 동의 직후여도 유효하다. */
    @Test
    void acceptsLaterExpiry() {
        LaunchSubscription subscription =
                new LaunchSubscription(" piyo@example.com ", "v1", consent, consent.plusSeconds(1));
        assertThat(subscription.getEmail()).isEqualTo("piyo@example.com");
        assertThat(subscription.getExpiresAt()).isEqualTo(consent.plusSeconds(1));
    }
}
