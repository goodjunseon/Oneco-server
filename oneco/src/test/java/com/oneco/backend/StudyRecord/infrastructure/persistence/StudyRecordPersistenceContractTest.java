package com.oneco.backend.StudyRecord.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oneco.backend.StudyRecord.application.dto.result.MemberItem;
import com.oneco.backend.StudyRecord.application.dto.result.QuizView;
import com.oneco.backend.StudyRecord.application.port.dto.QuizForGrading;
import com.oneco.backend.StudyRecord.application.port.out.FamilyRelationQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.QuizQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordPersistencePort;
import com.oneco.backend.StudyRecord.domain.exception.constant.StudyErrorCode;
import com.oneco.backend.StudyRecord.domain.quizAttempt.CorrectCount;
import com.oneco.backend.StudyRecord.domain.quizAttempt.QuizAttempt;
import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.dailycontent.domain.common.ImageFile;
import com.oneco.backend.dailycontent.domain.common.WebLink;
import com.oneco.backend.dailycontent.domain.dailycontent.ContentDescription;
import com.oneco.backend.dailycontent.domain.dailycontent.DailyContent;
import com.oneco.backend.dailycontent.domain.dailycontent.DailyContentId;
import com.oneco.backend.dailycontent.domain.dailycontent.DaySequence;
import com.oneco.backend.dailycontent.domain.dailycontent.Keyword;
import com.oneco.backend.dailycontent.domain.news.NewsItem;
import com.oneco.backend.dailycontent.domain.news.NewsItemOrder;
import com.oneco.backend.dailycontent.domain.quiz.AnswerIndex;
import com.oneco.backend.dailycontent.domain.quiz.QuestionOrder;
import com.oneco.backend.dailycontent.domain.quiz.Quiz;
import com.oneco.backend.dailycontent.domain.quiz.QuizOptions;
import com.oneco.backend.family.domain.relation.FamilyRelation;
import com.oneco.backend.global.config.JpaConfig;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.member.domain.SystemRole;
import com.oneco.backend.mission.domain.mission.MissionId;

@DataJpaTest
@ActiveProfiles("test")
@Import({StudyRecordPersistenceAdapter.class, QuizQueryAdapter.class, FamilyRelationQueryAdapter.class, JpaConfig.class})
class StudyRecordPersistenceContractTest {

	@Autowired
	private TestEntityManager entityManager;
	@Autowired
	private StudyRecordPersistencePort studyRecords;
	@Autowired
	private QuizQueryPort quizzes;
	@Autowired
	private FamilyRelationQueryPort familyRelations;

	@Test
	// H2 quotes JDBC string bindings in JSON columns; MySQL treats them as JSON documents.
	@Sql(statements = "alter table quiz_attempt alter column answers varchar")
	void saveReturnsGeneratedAttemptIdAndFetchRestoresQuizIdsAndAnswers() throws Exception {
		assertTrue(studyRecords.findByIdWithAttempts(Long.MAX_VALUE).isEmpty());
		List<Long> quizIds = List.of(30L, 10L, 20L);
		StudyRecord studyRecord = StudyRecord.openStudy(
			MissionId.of(1L), MemberId.of(2L), CategoryId.of(3L), DailyContentId.of(4L));
		studyRecord.startQuizAttempt(quizIds);

		StudyRecord saved = studyRecords.save(studyRecord);
		Long attemptId = saved.getAttempts().get(0).getId();
		assertNotNull(attemptId);
		entityManager.clear();

		StudyRecord loaded = studyRecords.findByIdWithAttempts(saved.getId()).orElseThrow();
		assertEquals(attemptId, loaded.getAttempts().get(0).getId());
		assertEquals(quizIds, loaded.getAttempts().get(0).getQuizIds());
		assertNull(loaded.getAttempts().get(0).getAnswers());
		assertEquals("[30,10,20]", column("select quiz_ids from quiz_attempt"));

		Map<Long, Integer> answers = Map.of(30L, 0, 10L, 1, 20L, 0);
		loaded.submitQuizAttempt(attemptId, answers, CorrectCount.of(3));
		studyRecords.save(loaded);
		ObjectMapper json = new ObjectMapper();
		assertEquals(json.valueToTree(answers), json.readTree((String) column("select answers from quiz_attempt")));
		entityManager.clear();

		QuizAttempt submitted = studyRecords.findByIdWithAttempts(saved.getId()).orElseThrow().getAttempts().get(0);
		assertEquals(answers, submitted.getAnswers());
	}

	@Test
	void contentRoundTripPreservesSequenceColumnsAndQuizOptions() {
		ImageFile image = ImageFile.of("https://example.com/image.png");
		DailyContent content = DailyContent.create(CategoryId.of(3L), new DaySequence(4),
			Keyword.of("물가"), ContentDescription.of("제목", "요약", "본문"), image);
		NewsItem news = content.addNewsItem("뉴스", new NewsItemOrder(2), WebLink.of("https://example.com/news"), image);
		List<String> options = List.of("첫 번째 보기", "두 번째 보기");
		Quiz first = content.addQuiz("문제 1", new QuestionOrder(2), QuizOptions.ofTexts(options), new AnswerIndex(1));
		Quiz second = content.addQuiz("문제 2", new QuestionOrder(5), QuizOptions.ofTexts(options), new AnswerIndex(2));

		entityManager.persistAndFlush(content);
		entityManager.clear();

		assertEquals(4, column("select day_sequence from daily_contents"));
		assertEquals(2, column("select item_order from news"));
		assertEquals(List.of(2, 5), entityManager.getEntityManager()
			.createNativeQuery("select question_order from quizzes order by question_order").getResultList());
		assertEquals("[\"첫 번째 보기\",\"두 번째 보기\"]",
			column("select options_json from quizzes where question_order = 2"));
		assertEquals(4, entityManager.find(DailyContent.class, content.getId()).getDaySequence().value());
		assertEquals(2, entityManager.find(NewsItem.class, news.getId()).getNewsItemOrder().value());
		assertEquals(2, entityManager.find(Quiz.class, first.getId()).getQuestionOrder().value());
		assertEquals(options, entityManager.find(Quiz.class, first.getId()).getOptions().getOptionTexts());

		List<Long> requestedOrder = List.of(second.getId(), first.getId());
		assertEquals(requestedOrder, quizzes.loadQuizzesByIds(requestedOrder).stream().map(QuizView::quizId).toList());
		assertEquals(requestedOrder,
			quizzes.loadQuizzesForGradingByIds(requestedOrder).stream().map(QuizForGrading::quizId).toList());
		List<Long> missingId = List.of(first.getId(), Long.MAX_VALUE);
		assertEquals(StudyErrorCode.QUIZ_NOT_FOUND.getCode(),
			assertThrows(BaseException.class, () -> quizzes.loadQuizzesByIds(missingId)).getCode());
		assertEquals(StudyErrorCode.QUIZ_NOT_FOUND.getCode(),
			assertThrows(BaseException.class, () -> quizzes.loadQuizzesForGradingByIds(missingId)).getCode());
	}

	@Test
	void childrenQueryReturnsConnectedMembersAndNicknames() {
		Member child = entityManager.persist(Member.createForOnboarding(null, "자녀", SystemRole.USER));
		Member disconnectedChild = entityManager.persist(Member.createForOnboarding(null, "다른 자녀", SystemRole.USER));
		MemberId parentId = MemberId.of(100L);
		entityManager.persist(FamilyRelation.connect(parentId, MemberId.of(child.getId())));
		FamilyRelation disconnected = FamilyRelation.connect(parentId, MemberId.of(disconnectedChild.getId()));
		disconnected.disconnect(parentId);
		entityManager.persistAndFlush(disconnected);
		entityManager.clear();

		assertEquals(List.of(new MemberItem(child.getId(), "자녀")),
			familyRelations.findChildIdsByParentId(parentId.getValue()));
	}

	private Object column(String query) {
		return entityManager.getEntityManager().createNativeQuery(query).getSingleResult();
	}
}
