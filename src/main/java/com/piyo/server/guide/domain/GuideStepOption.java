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

/** 선택형 안내에서 수령 카드로 연결할 코드와 두 언어의 표기를 보관한다. */
@Entity
@Table(
        name = "guide_step_option",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_guide_step_method",
                        columnNames = {"guide_step_id", "method_code"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuideStepOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_step_id", nullable = false)
    private GuideStep guideStep;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "method_code", nullable = false, length = 24)
    private CardType methodCode;

    @Column(name = "label_ko", nullable = false, length = 80)
    private String labelKo;

    @Column(name = "label_ja", nullable = false, length = 120)
    private String labelJa;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    /** 선택형 단계에 모바일 또는 편의점 수령 카드를 연결한다. */
    public GuideStepOption(GuideStep guideStep, CardType methodCode, String labelKo, String labelJa, int displayOrder) {
        if (guideStep.getBodyType() != GuideStep.BodyType.OPTION) {
            throw new IllegalArgumentException("선택형 단계에만 수령 방법을 추가할 수 있습니다.");
        }
        if (methodCode != CardType.PICKUP_MOBILE && methodCode != CardType.PICKUP_STORE) {
            throw new IllegalArgumentException("수령 카드 코드를 선택해 주세요.");
        }
        this.guideStep = guideStep;
        this.methodCode = methodCode;
        this.labelKo = labelKo;
        this.labelJa = labelJa;
        this.displayOrder = displayOrder;
    }
}
