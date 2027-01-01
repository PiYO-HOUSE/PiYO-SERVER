package com.piyo.server.guide.domain;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.piyo.server.concert.domain.TicketVendor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** 안내 단계별 필수 본문과 수령 선택지의 생성 규칙을 검증한다. */
class GuideStepTest {
    private final Guide guide = new Guide(new TicketVendor("A", "예매처"), CardType.APPLY, "응모", "준비물");

    /** 텍스트는 본문이, 이미지는 저장소 키가 필요하다. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void requiresContentForTextAndImage(String blank) {
        assertThatIllegalArgumentException().isThrownBy(() -> GuideStep.text(guide, 1, "입력", null, blank));
        assertThatIllegalArgumentException().isThrownBy(() -> GuideStep.image(guide, 2, "사진", null, blank));
    }

    /** 선택형이 아닌 단계에는 수령 선택지를 연결할 수 없다. */
    @Test
    void rejectsOptionOnTextStep() {
        GuideStep step = GuideStep.text(guide, 1, "입력", null, "연락처 입력");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GuideStepOption(step, CardType.PICKUP_STORE, "편의점", "コンビニ", 1));
    }

    /** 수령 카드 외의 코드는 선택지의 목적지가 될 수 없다. */
    @ParameterizedTest
    @EnumSource(
            value = CardType.class,
            names = {"SIGNUP", "APPLY", "RESULT"})
    void rejectsNonPickupCard(CardType code) {
        GuideStep step = GuideStep.option(guide, 5, "수령", null);
        assertThatIllegalArgumentException().isThrownBy(() -> new GuideStepOption(step, code, "선택", "選択", 1));
    }
}
