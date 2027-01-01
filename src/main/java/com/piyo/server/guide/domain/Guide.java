package com.piyo.server.guide.domain;

import com.piyo.server.concert.domain.TicketVendor;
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
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 한 예매처의 카드 종류별 안내를 한 건씩 관리한다. */
@Entity
@Table(
        name = "guide",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_guide_vendor_card",
                        columnNames = {"ticket_vendor_id", "card_type"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Guide {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_vendor_id", nullable = false)
    private TicketVendor ticketVendor;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "card_type", nullable = false, length = 24)
    private CardType cardType;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 500)
    private String summary;

    @ColumnDefault("false")
    @Column(name = "is_published", nullable = false)
    private boolean published;

    /** 가이드 홈에 표시할 제목과 준비물 요약을 받아 비공개 카드로 생성한다. */
    public Guide(TicketVendor ticketVendor, CardType cardType, String title, String summary) {
        this.ticketVendor = ticketVendor;
        this.cardType = cardType;
        this.title = title;
        this.summary = summary;
    }

    /** 안내 준비가 끝난 카드를 홈과 상세 조회에 공개한다. */
    public void publish() {
        this.published = true;
    }
}
