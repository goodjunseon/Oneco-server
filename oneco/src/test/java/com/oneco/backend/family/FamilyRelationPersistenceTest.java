package com.oneco.backend.family;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.oneco.backend.family.application.port.out.FamilyRelationPersistencePort;
import com.oneco.backend.family.domain.exception.constant.FamilyErrorCode;
import com.oneco.backend.family.domain.relation.FamilyRelation;
import com.oneco.backend.family.infrastructure.persistence.FamilyRelationPersistenceAdapter;
import com.oneco.backend.global.config.JpaConfig;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;

@DataJpaTest
@ActiveProfiles("test")
@Import({JpaConfig.class, FamilyRelationPersistenceAdapter.class})
class FamilyRelationPersistenceTest {

	@Autowired
	private FamilyRelationPersistencePort relations;

	@Test
	void duplicateRelationReturnsExistingErrorFromSave() {
		MemberId parentId = MemberId.of(1L);
		MemberId childId = MemberId.of(2L);
		FamilyRelation first = relations.save(FamilyRelation.connect(parentId, childId));
		assertNotNull(first.getId());

		BaseException exception = assertThrows(BaseException.class,
			() -> relations.save(FamilyRelation.connect(parentId, childId)));

		assertEquals(FamilyErrorCode.FAMILY_RELATION_ALREADY_EXISTS.getCode(), exception.getCode());
	}
}
