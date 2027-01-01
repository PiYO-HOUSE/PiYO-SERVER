package com.piyo.server.guide.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 카드 안에서 표시 순서와 본문 유형을 가진 안내 단계다. */
@Entity
@Table(
        name = "guide_step",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_guide_step_order",
                        columnNames = {"guide_id", "step_order"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuideStep {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 단계 본문을 그릴 때 필요한 화면 유형이다. */
    public enum BodyType {
        TEXT,
        IMAGE,
        OPTION
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_id", nullable = false)
    private Guide guide;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 500)
    private String subtitle;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "body_type", nullable = false, length = 16)
    private BodyType bodyType;

    @Column(name = "body_text", columnDefinition = "TEXT")
    private String bodyText;

    @Column(name = "image_key", length = 512)
    private String imageKey;

    /** 유형별 생성 메서드에서 공통 필드를 설정한다. */
    private GuideStep(Guide guide, int stepOrder, String title, String subtitle, BodyType bodyType) {
        this.guide = guide;
        this.stepOrder = stepOrder;
        this.title = title;
        this.subtitle = subtitle;
        this.bodyType = bodyType;
    }

    /** 본문이 있는 텍스트 안내를 만든다. */
    public static GuideStep text(Guide guide, int stepOrder, String title, String subtitle, String bodyText) {
        if (bodyText == null || bodyText.isBlank()) {
            throw new IllegalArgumentException("텍스트 안내에는 본문이 필요합니다.");
        }
        GuideStep step = new GuideStep(guide, stepOrder, title, subtitle, BodyType.TEXT);
        step.bodyText = bodyText;
        return step;
    }

    /** 저장소의 이미지 키로 이미지 안내를 만든다. */
    public static GuideStep image(Guide guide, int stepOrder, String title, String subtitle, String imageKey) {
        if (imageKey == null || imageKey.isBlank()) {
            throw new IllegalArgumentException("이미지 안내에는 이미지 키가 필요합니다.");
        }
        GuideStep step = new GuideStep(guide, stepOrder, title, subtitle, BodyType.IMAGE);
        step.imageKey = imageKey;
        return step;
    }

    /** 수령 방법을 고르는 단계를 만들고 선택지는 별도 행으로 저장한다. */
    public static GuideStep option(Guide guide, int stepOrder, String title, String subtitle) {
        return new GuideStep(guide, stepOrder, title, subtitle, BodyType.OPTION);
    }
}
