package com.piyo.server.concert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한 공연의 판매 회차별로 접수 방식, 시연 상태와 발표 일정을 관리한다. */
@Entity
@Table(name = "application_round")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApplicationRound {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "concert_id", nullable = false)
    private Concert concert;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "sale_type", nullable = false, length = 32)
    private String saleType;

    @Column(name = "sale_status", nullable = false, length = 16)
    private String saleStatus;

    @Column(name = "opens_on", nullable = false)
    private LocalDate opensOn;

    @Column(name = "opens_time")
    private LocalTime opensTime;

    @Column(name = "closes_on")
    private LocalDate closesOn;

    @Column(name = "closes_time")
    private LocalTime closesTime;

    @Column(name = "result_on")
    private LocalDate resultOn;

    @Column(name = "result_time")
    private LocalTime resultTime;

    /** 접수 시작일만 확정된 회차도 생성할 수 있다. */
    @Builder
    private ApplicationRound(
            Concert concert,
            String title,
            String saleType,
            String saleStatus,
            LocalDate opensOn,
            LocalTime opensTime,
            LocalDate closesOn,
            LocalTime closesTime,
            LocalDate resultOn,
            LocalTime resultTime) {
        if (opensOn == null) {
            throw new IllegalArgumentException("접수 시작일이 필요합니다.");
        }
        if (closesOn != null && closesOn.isBefore(opensOn)) {
            throw new IllegalArgumentException("접수 마감일은 시작일보다 빠를 수 없습니다.");
        }
        if (opensOn.equals(closesOn) && opensTime != null && closesTime != null && closesTime.isBefore(opensTime)) {
            throw new IllegalArgumentException("당일 접수 마감 시각은 시작 시각보다 빠를 수 없습니다.");
        }
        this.concert = concert;
        this.title = title;
        this.saleType = saleType;
        this.saleStatus = saleStatus;
        this.opensOn = opensOn;
        this.opensTime = opensTime;
        this.closesOn = closesOn;
        this.closesTime = closesTime;
        this.resultOn = resultOn;
        this.resultTime = resultTime;
    }
}
