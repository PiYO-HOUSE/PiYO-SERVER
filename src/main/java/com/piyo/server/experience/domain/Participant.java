package com.piyo.server.experience.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 닉네임 등록 요청 한 건과 이후 설문에 사용할 외부 체험 ID를 관리한다. */
@Entity
@Table(name = "participant")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Participant {
    private static final int MAX_NICKNAME_LENGTH = 6;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "experience_id", nullable = false, unique = true, length = 36, updatable = false)
    private UUID experienceId;

    @Column(nullable = false, unique = true, length = MAX_NICKNAME_LENGTH)
    private String nickname;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "request_key", nullable = false, unique = true, length = 36, updatable = false)
    private UUID requestKey;

    @Generated
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** 요청 키는 클라이언트에서 받고, 외부 체험 ID는 등록 시 서버에서 발급한다. */
    public Participant(String nickname, UUID requestKey) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("닉네임이 필요합니다.");
        }
        String trimmed = nickname.strip();
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_NICKNAME_LENGTH) {
            throw new IllegalArgumentException("닉네임은 " + MAX_NICKNAME_LENGTH + "자까지 입력할 수 있습니다.");
        }
        if (requestKey == null) {
            throw new IllegalArgumentException("체험 등록 요청 키가 필요합니다.");
        }
        this.nickname = trimmed;
        this.requestKey = requestKey;
        this.experienceId = UUID.randomUUID();
    }
}
