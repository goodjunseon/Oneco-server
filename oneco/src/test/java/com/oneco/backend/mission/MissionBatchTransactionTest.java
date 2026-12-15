package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.global.config.JpaConfig;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.port.out.MissionBatchPort;
import com.oneco.backend.mission.application.service.MissionBatchService;
import com.oneco.backend.mission.application.service.MissionStatusChanger;
import com.oneco.backend.mission.domain.judge.MissionJudgementService;
import com.oneco.backend.mission.domain.mission.Mission;
import com.oneco.backend.mission.domain.mission.MissionPeriod;
import com.oneco.backend.mission.domain.mission.MissionStatus;
import com.oneco.backend.mission.infrastructure.MissionJpaRepository;
import com.oneco.backend.mission.infrastructure.MissionPersistenceAdapter;

@DataJpaTest
@ActiveProfiles("test")
@Import({JpaConfig.class, MissionPersistenceAdapter.class, MissionStatusChanger.class,
	MissionBatchService.class, MissionBatchTransactionTest.BatchConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MissionBatchTransactionTest {
	@TestConfiguration
	static class BatchConfig {
		@Bean
		@org.springframework.context.annotation.Primary
		MissionBatchPort testBatchPort() {
			return mock(MissionBatchPort.class);
		}
	}

	@Autowired MissionBatchPort batchPort;
	@Autowired MissionBatchService batch;
	@Autowired MissionJpaRepository repository;
	@Autowired PlatformTransactionManager transactions;
	@MockitoBean MissionJudgementService judgement;

	@Test
	void failedItemDoesNotPreventNextItemFromCommitting() {
		LocalDate today = LocalDate.now();
		Mission invalid = create(today);
		Mission valid = create(today);
		valid.decideApproval(MemberId.of(2L), true, today.minusDays(1));
		invalid = repository.saveAndFlush(invalid);
		valid = repository.saveAndFlush(valid);
		when(batchPort.findAllMissionsStartingToday(any())).thenReturn(List.of(invalid, valid));

		new TransactionTemplate(transactions).executeWithoutResult(status -> {
			batch.startScheduledMissions();
			status.setRollbackOnly();
		});

		assertEquals(MissionStatus.APPROVAL_REQUEST, repository.findById(invalid.getId()).orElseThrow().getStatus());
		assertEquals(MissionStatus.IN_PROGRESS, repository.findById(valid.getId()).orElseThrow().getStatus());
	}

	@Test
	void failedOverdueItemDoesNotRollBackNextItem() {
		LocalDate today = LocalDate.now();
		Mission invalid = create(today.minusDays(2));
		Mission valid = create(today.minusDays(2));
		valid.decideApproval(MemberId.of(2L), true, today.minusDays(2));
		invalid = repository.saveAndFlush(invalid);
		valid = repository.saveAndFlush(valid);
		when(batchPort.findAllOverdueMissions(any())).thenReturn(List.of(invalid, valid));

		new TransactionTemplate(transactions).executeWithoutResult(status -> {
			batch.failOverdueMissions();
			status.setRollbackOnly();
		});

		assertEquals(MissionStatus.APPROVAL_REQUEST, repository.findById(invalid.getId()).orElseThrow().getStatus());
		assertEquals(MissionStatus.FAILED, repository.findById(valid.getId()).orElseThrow().getStatus());
	}

	private Mission create(LocalDate today) {
		return Mission.of(MemberId.of(1L), MemberId.of(2L), FamilyRelationId.of(3L), CategoryId.of(4L),
			MissionPeriod.of(today, today.plusDays(1)), null);
	}
}
