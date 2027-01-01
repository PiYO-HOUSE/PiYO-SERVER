package com.piyo.server.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 출시 알림 신청 주소와 동의 당시의 문구 버전 및 보유 기한을 기록한다. */
@Entity
@Table(name = "launch_subscription")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LaunchSubscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "consent_version", nullable = false, length = 40)
    private String consentVersion;

    @Column(name = "consented_at", nullable = false)
    private LocalDateTime consentedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** 동의한 신청의 주소를 정리하고 서버에서 정한 동의 시각과 만료 시각을 보관한다. */
    public LaunchSubscription(String email, String consentVersion, LocalDateTime consentedAt, LocalDateTime expiresAt) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("알림을 받을 이메일이 필요합니다.");
        }
        if (consentVersion == null || consentVersion.isBlank()) {
            throw new IllegalArgumentException("동의 문구 버전이 필요합니다.");
        }
        if (consentedAt == null || expiresAt == null) {
            throw new IllegalArgumentException("동의 시각과 만료 시각이 필요합니다.");
        }
        if (!expiresAt.isAfter(consentedAt)) {
            throw new IllegalArgumentException("만료 시각은 동의 시각 이후여야 합니다.");
        }
        this.email = email.strip();
        this.consentVersion = consentVersion;
        this.consentedAt = consentedAt;
        this.expiresAt = expiresAt;
    }
}
