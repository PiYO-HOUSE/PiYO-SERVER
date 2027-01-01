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
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공연의 아티스트와 예매처, 공연 일정을 보관한다. */
@Entity
@Table(name = "concert")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Concert {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private Artist artist;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_vendor_id", nullable = false)
    private TicketVendor ticketVendor;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "poster_key", length = 512)
    private String posterKey;

    @Column(nullable = false, length = 180)
    private String venue;

    @Column(name = "show_date", nullable = false)
    private LocalDate showDate;

    @Column(name = "show_time")
    private LocalTime showTime;

    /** 공연 날짜는 필수이며 시각과 포스터는 나중에 정할 수 있다. */
    public Concert(
            Artist artist,
            TicketVendor ticketVendor,
            String title,
            String posterKey,
            String venue,
            LocalDate showDate,
            LocalTime showTime) {
        this.artist = artist;
        this.ticketVendor = ticketVendor;
        this.title = title;
        this.posterKey = posterKey;
        this.venue = venue;
        this.showDate = showDate;
        this.showTime = showTime;
    }
}
