package com.piyo.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.piyo.server.concert.domain.ApplicationRound;
import com.piyo.server.concert.domain.Artist;
import com.piyo.server.concert.domain.Concert;
import com.piyo.server.concert.domain.TicketVendor;
import com.piyo.server.experience.domain.Feedback;
import com.piyo.server.experience.domain.Participant;
import com.piyo.server.guide.domain.CardType;
import com.piyo.server.guide.domain.Guide;
import com.piyo.server.guide.domain.GuideStep;
import com.piyo.server.guide.domain.GuideStepOption;
import com.piyo.server.subscription.domain.LaunchSubscription;
import jakarta.persistence.EntityManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

/** 테스트 프로필의 H2에서 가이드 MVP의 영속성 매핑과 고유 제약을 검증한다. */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class GuideMvpEntityTest {

    @Autowired
    private EntityManager em;

    /** 테스트 스키마에서 일곱 외래 키가 가리키는 테이블과 PK를 확인한다. */
    @Test
    void schema_linksForeignKeysToExpectedIds(@Autowired DataSource dataSource) throws SQLException {
        List<String> links = new ArrayList<>();
        try (var connection = dataSource.getConnection()) {
            var metadata = connection.getMetaData();
            for (String table :
                    List.of("CONCERT", "APPLICATION_ROUND", "GUIDE", "GUIDE_STEP", "GUIDE_STEP_OPTION", "FEEDBACK")) {
                try (var keys = metadata.getImportedKeys(null, connection.getSchema(), table)) {
                    while (keys.next()) {
                        links.add(table + "." + keys.getString("FKCOLUMN_NAME") + " -> "
                                + keys.getString("PKTABLE_NAME") + "." + keys.getString("PKCOLUMN_NAME"));
                    }
                }
            }
        }
        assertThat(links)
                .contains(
                        "CONCERT.ARTIST_ID -> ARTIST.ID",
                        "CONCERT.TICKET_VENDOR_ID -> TICKET_VENDOR.ID",
                        "APPLICATION_ROUND.CONCERT_ID -> CONCERT.ID",
                        "GUIDE.TICKET_VENDOR_ID -> TICKET_VENDOR.ID",
                        "GUIDE_STEP.GUIDE_ID -> GUIDE.ID",
                        "GUIDE_STEP_OPTION.GUIDE_STEP_ID -> GUIDE_STEP.ID",
                        "FEEDBACK.PARTICIPANT_ID -> PARTICIPANT.ID");
    }

    /** 회차에서 공연과 예매처를 찾고 같은 예매처의 카드 및 선택지까지 다시 읽는다. */
    @Test
    void roundAndGuide_shareVendorAndKeepSeparateSchedules() {
        Artist artist = save(new Artist("피요", null));
        TicketVendor vendor = save(new TicketVendor("A", "예매처 A"));
        Concert concert = save(new Concert(artist, vendor, "공연", null, "공연장", LocalDate.of(2027, 3, 14), null));
        ApplicationRound round = save(ApplicationRound.builder()
                .concert(concert)
                .title("선행")
                .saleType("LOTTERY")
                .saleStatus("CLOSED")
                .opensOn(LocalDate.of(2027, 1, 5))
                .resultOn(LocalDate.of(2027, 1, 18))
                .resultTime(LocalTime.of(15, 0))
                .build());
        Guide guide = save(new Guide(vendor, CardType.APPLY, "응모", "연락처 준비"));
        GuideStep text = save(GuideStep.text(guide, 1, "입력", null, "연락처 입력"));
        GuideStep image = save(GuideStep.image(guide, 2, "확인", null, "apply/02.png"));
        GuideStep step = save(GuideStep.option(guide, 5, "수령", null));
        GuideStepOption option = save(new GuideStepOption(step, CardType.PICKUP_MOBILE, "모바일", "モバイル", 1));

        em.flush();
        em.clear();

        ApplicationRound loaded = em.find(ApplicationRound.class, round.getId());
        assertThat(loaded.getConcert().getArtist().getName()).isEqualTo("피요");
        assertThat(loaded.getConcert().getShowTime()).isNull();
        assertThat(loaded.getResultTime()).isEqualTo(LocalTime.of(15, 0));
        assertThat(loaded.getClosesOn()).isNull();
        GuideStepOption choice = em.find(GuideStepOption.class, option.getId());
        assertThat(choice.getMethodCode()).isEqualTo(CardType.PICKUP_MOBILE);
        assertThat(choice.getGuideStep().getBodyType()).isEqualTo(GuideStep.BodyType.OPTION);
        Guide card = choice.getGuideStep().getGuide();
        assertThat(card.getTicketVendor().getId())
                .isEqualTo(loaded.getConcert().getTicketVendor().getId());
        assertThat(card.getCardType()).isEqualTo(CardType.APPLY);
        assertThat(card.isPublished()).isFalse();
        card.publish();
        em.flush();
        em.clear();
        assertThat(em.find(Guide.class, guide.getId()).isPublished()).isTrue();
        assertThat(em.find(GuideStep.class, text.getId()).getBodyText()).isEqualTo("연락처 입력");
        assertThat(em.find(GuideStep.class, image.getId()).getImageKey()).isEqualTo("apply/02.png");
    }

    /** 외부 체험 UUID와 FK에 쓰는 내부 PK를 구분하고 DB가 채우는 시각을 확인한다. */
    @Test
    void feedback_referencesParticipantAndKeepsDisplayName() {
        UUID key = UUID.randomUUID();
        Participant participant = save(new Participant(" PiYo ", key));
        Feedback feedback = save(new Feedback(participant, 5, "  "));
        LocalDateTime consentedAt = LocalDateTime.of(2027, 1, 2, 10, 0);
        LaunchSubscription subscription =
                save(new LaunchSubscription(" piyo@example.com ", "v1", consentedAt, consentedAt.plusDays(1)));

        em.flush();
        em.clear();

        Feedback stored = em.find(Feedback.class, feedback.getId());
        assertThat(stored.getParticipant().getId()).isEqualTo(participant.getId());
        assertThat(stored.getParticipant().getExperienceId()).isEqualTo(participant.getExperienceId());
        assertThat(stored.getParticipant().getRequestKey()).isEqualTo(key);
        assertThat(stored.getParticipant().getNickname()).isEqualTo("PiYo");
        assertThat(stored.getParticipant().getCreatedAt()).isNotNull();
        assertThat(stored.getSubmittedAt()).isNotNull();
        assertThat(stored.getCommentText()).isNull();
        assertThat(stored.getRating()).isEqualTo(5);
        LaunchSubscription saved = em.find(LaunchSubscription.class, subscription.getId());
        assertThat(saved.getEmail()).isEqualTo("piyo@example.com");
        assertThat(saved.getExpiresAt()).isEqualTo(consentedAt.plusDays(1));
    }

    /** 같은 코드로 예매처를 두 번 등록할 수 없다. */
    @Test
    void ticketVendor_rejectsDuplicateCode() {
        save(new TicketVendor("A", "첫 번째"));
        assertDuplicate(new TicketVendor("A", "두 번째"));
    }

    /** 같은 요청 키는 닉네임이 달라도 중복이다. */
    @Test
    void participant_rejectsDuplicateRequestKey() {
        UUID key = UUID.randomUUID();
        save(new Participant("첫번째", key));
        assertDuplicate(new Participant("두번째", key));
    }

    /** 표시 원문은 유지하되 영문 대소문자만 다른 닉네임을 거절한다. */
    @Test
    void participant_rejectsCaseVariant() {
        save(new Participant("PiYo", UUID.randomUUID()));
        assertDuplicate(new Participant("pIyo", UUID.randomUUID()));
    }

    /** 외부 체험 ID를 재사용하는 직접 INSERT도 DB에서 차단해야 한다. */
    @Test
    void participant_rejectsDuplicateExperienceId() {
        Participant participant = save(new Participant("첫등록", UUID.randomUUID()));
        assertThatThrownBy(() -> em.createNativeQuery(
                                "insert into participant (experience_id, nickname, request_key) values (?1, ?2, ?3)")
                        .setParameter(1, participant.getExperienceId().toString())
                        .setParameter(2, "재등록")
                        .setParameter(3, UUID.randomUUID().toString())
                        .executeUpdate())
                .isInstanceOfSatisfying(ConstraintViolationException.class, ex -> assertThat(ex.getSQLState())
                        .isEqualTo("23505"));
    }

    /** 체험 하나에 두 번째 설문을 넣을 수 없다. */
    @Test
    void feedback_rejectsSecondSubmission() {
        Participant participant = save(new Participant("피요", UUID.randomUUID()));
        save(new Feedback(participant, 5, null));
        assertDuplicate(new Feedback(participant, 1, "두 번째"));
    }

    /** 다른 예매처는 같은 카드 종류를 쓸 수 있다. */
    @Test
    void guide_isUniqueWithinVendor() {
        TicketVendor vendor = save(new TicketVendor("A", "예매처 A"));
        TicketVendor other = save(new TicketVendor("B", "예매처 B"));
        save(new Guide(vendor, CardType.APPLY, "응모", "준비물"));
        save(new Guide(other, CardType.APPLY, "응모", "준비물"));
        assertDuplicate(new Guide(vendor, CardType.APPLY, "두 번째", "준비물"));
    }

    /** 같은 순번을 다른 카드에서 사용하되 카드 안에서는 중복을 거절한다. */
    @Test
    void step_isUniqueWithinGuide() {
        TicketVendor vendor = save(new TicketVendor("A", "예매처 A"));
        Guide guide = save(new Guide(vendor, CardType.SIGNUP, "가입", "준비물"));
        Guide other = save(new Guide(vendor, CardType.RESULT, "확인", "준비물"));
        save(GuideStep.text(guide, 1, "제목", null, "내용"));
        save(GuideStep.text(other, 1, "제목", null, "내용"));
        assertDuplicate(GuideStep.image(guide, 1, "사진", null, "image.png"));
    }

    /** 같은 수령 코드라도 단계가 다르면 각각 저장하고 조회할 수 있다. */
    @Test
    void method_canBeReusedAcrossSteps() {
        TicketVendor vendor = save(new TicketVendor("A", "예매처 A"));
        Guide guide = save(new Guide(vendor, CardType.APPLY, "응모", "준비물"));
        GuideStep first = save(GuideStep.option(guide, 1, "첫 수령", null));
        GuideStep second = save(GuideStep.option(guide, 2, "두 번째 수령", null));
        save(new GuideStepOption(first, CardType.PICKUP_STORE, "편의점", "コンビニ", 1));
        save(new GuideStepOption(second, CardType.PICKUP_STORE, "편의점", "コンビニ", 1));

        em.flush();
        em.clear();

        List<Long> stepIds = em.createQuery(
                        "select o.guideStep.id from GuideStepOption o where o.methodCode = :code", Long.class)
                .setParameter("code", CardType.PICKUP_STORE)
                .getResultList();
        assertThat(stepIds).containsExactlyInAnyOrder(first.getId(), second.getId());
    }

    /** 한 단계에서 같은 수령 방법을 표시 순서만 바꿔 다시 넣을 수 없다. */
    @Test
    void method_isUniqueWithinStep() {
        TicketVendor vendor = save(new TicketVendor("A", "예매처 A"));
        Guide guide = save(new Guide(vendor, CardType.APPLY, "응모", "준비물"));
        GuideStep step = save(GuideStep.option(guide, 5, "수령", null));
        save(new GuideStepOption(step, CardType.PICKUP_STORE, "편의점", "コンビニ", 1));
        save(new GuideStepOption(step, CardType.PICKUP_MOBILE, "모바일", "モバイル", 2));
        assertDuplicate(new GuideStepOption(step, CardType.PICKUP_STORE, "편의점", "コンビニ", 3));
    }

    /** 연관 데이터 구성에 쓸 엔티티를 영속화한다. */
    private <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }

    /** H2의 고유 제약 위반 SQLState를 확인해 다른 종류의 저장 오류와 구분한다. */
    private void assertDuplicate(Object entity) {
        em.flush();
        assertThatThrownBy(() -> {
                    em.persist(entity);
                    em.flush();
                })
                .isInstanceOfSatisfying(ConstraintViolationException.class, ex -> assertThat(ex.getSQLState())
                        .isEqualTo("23505"));
    }
}
