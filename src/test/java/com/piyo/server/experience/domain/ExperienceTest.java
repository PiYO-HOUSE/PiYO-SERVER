package com.piyo.server.experience.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** 체험 등록과 피드백 생성 규칙을 DB 없이 검증한다. */
class ExperienceTest {
    private final UUID key = UUID.randomUUID();

    /** 앞뒤 공백을 제외한 여섯 글자의 원래 표기를 유지한다. */
    @Test
    void participant_acceptsSixCharactersAfterTrimming() {
        Participant participant = new Participant("  PiYo한글  ", key);
        assertThat(participant.getNickname()).isEqualTo("PiYo한글");
        assertThat(participant.getRequestKey()).isEqualTo(key);
    }

    /** 비어 있거나 여섯 글자를 초과한 닉네임은 거부한다. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "가나다라마바사"})
    void participant_rejectsInvalidNickname(String nickname) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Participant(nickname, key));
    }

    /** 재시도에 필요한 요청 키가 없으면 등록할 수 없다. */
    @Test
    void participant_requiresRequestKey() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Participant("피요", null));
    }

    /** 만족도 최솟값과 최댓값을 모두 허용한다. */
    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    void feedback_acceptsRatingBoundaries(int rating) {
        Feedback feedback = new Feedback(new Participant("피요", key), rating, "  의견  ");
        assertThat(feedback.getRating()).isEqualTo(rating);
        assertThat(feedback.getCommentText()).isEqualTo("의견");
    }

    /** 만족도가 1~5점을 벗어나면 제출할 수 없다. */
    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void feedback_rejectsOutOfRangeRating(int rating) {
        Participant participant = new Participant("피요", key);
        assertThatIllegalArgumentException().isThrownBy(() -> new Feedback(participant, rating, null));
    }
}
