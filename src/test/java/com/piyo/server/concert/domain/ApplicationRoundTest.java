package com.piyo.server.concert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

/** 일정이 일부만 확정된 회차와 접수 기간의 경계값을 검증한다. */
class ApplicationRoundTest {
    private final LocalDate start = LocalDate.of(2027, 1, 10);

    /** 접수 시작일이 정해진 회차의 공통 입력을 준비한다. */
    private ApplicationRound.ApplicationRoundBuilder round() {
        Concert concert = new Concert(
                new Artist("피요", null), new TicketVendor("A", "예매처"), "공연", null, "공연장", start.plusMonths(1), null);
        return ApplicationRound.builder()
                .concert(concert)
                .title("선행")
                .saleType("LOTTERY")
                .saleStatus("OPEN")
                .opensOn(start);
    }

    /** 접수 시작일은 필수지만 마감일은 추후 확정할 수 있다. */
    @Test
    void requiresOnlyStartDate() {
        assertThat(round().build().getClosesOn()).isNull();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> round().opensOn(null).build());
    }

    /** 마감일이 접수 시작일보다 앞설 수 없다. */
    @Test
    void rejectsEarlierClosingDate() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> round().closesOn(start.minusDays(1)).build());
    }

    /** 당일 접수는 마감 시각이 시작 시각보다 빠른 경우에만 거부한다. */
    @Test
    void comparesKnownTimesOnSameDay() {
        assertThatIllegalArgumentException().isThrownBy(() -> round().closesOn(start)
                .opensTime(LocalTime.NOON)
                .closesTime(LocalTime.NOON.minusMinutes(1))
                .build());
        assertThat(round().closesOn(start)
                        .opensTime(LocalTime.NOON)
                        .closesTime(LocalTime.NOON)
                        .build()
                        .getClosesTime())
                .isEqualTo(LocalTime.NOON);
        assertThat(round().closesOn(start).opensTime(LocalTime.NOON).build().getClosesTime())
                .isNull();
    }

    /** 다음 날에는 시작 시각보다 이른 시각에 마감할 수 있다. */
    @Test
    void acceptsOvernightRound() {
        ApplicationRound round = round().opensTime(LocalTime.NOON)
                .closesOn(start.plusDays(1))
                .closesTime(LocalTime.MIDNIGHT)
                .build();
        assertThat(round.getClosesOn()).isEqualTo(start.plusDays(1));
    }
}
