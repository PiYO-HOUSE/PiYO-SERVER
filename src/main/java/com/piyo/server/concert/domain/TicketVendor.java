package com.piyo.server.concert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공연과 가이드를 연결하는 예매처를 고유 코드로 구분한다. */
@Entity
@Table(name = "ticket_vendor")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TicketVendor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    /** 예매처 코드와 화면 표시명을 등록한다. */
    public TicketVendor(String code, String name) {
        this.code = code;
        this.name = name;
    }
}
