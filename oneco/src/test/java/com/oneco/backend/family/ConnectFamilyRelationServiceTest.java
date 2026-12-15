package com.oneco.backend.family;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.oneco.backend.family.application.dto.command.ConnectFamilyRelationCommand;
import com.oneco.backend.family.application.dto.result.FamilyRelationResult;
import com.oneco.backend.family.application.port.out.FamilyRelationPersistencePort;
import com.oneco.backend.family.application.port.out.MemberLookupPort;
import com.oneco.backend.family.application.service.ConnectFamilyRelationService;
import com.oneco.backend.family.domain.exception.constant.FamilyErrorCode;
import com.oneco.backend.family.domain.relation.FamilyRelation;
import com.oneco.backend.family.domain.relation.RelationStatus;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;

class ConnectFamilyRelationServiceTest {

	private static final MemberId PARENT = MemberId.of(1L);
	private static final MemberId CHILD = MemberId.of(2L);
	private static final ConnectFamilyRelationCommand COMMAND = new ConnectFamilyRelationCommand(1L, 2L);

	private final FamilyRelationPersistencePort relations = mock(FamilyRelationPersistencePort.class);
	private final MemberLookupPort members = mock(MemberLookupPort.class);
	private final ConnectFamilyRelationService service = new ConnectFamilyRelationService(relations, members);

	@Test
	void connect_rejectsUnknownMemberBeforeCheckingLimits() {
		assertError(FamilyErrorCode.FAMILY_MEMBER_NOT_FOUND);
		verifyNoInteractions(relations);
	}

	@Test
	void connect_rejectsChildLimitBeforeParentLimit() {
		registerMembers();
		when(relations.countActiveChildrenByParentId(PARENT)).thenReturn(4);

		assertError(FamilyErrorCode.FAMILY_RELATION_PARENT_CHILD_LIMIT_EXCEEDED);
		verify(relations, never()).countActiveParentsByChildId(CHILD);
	}

	@Test
	void connect_rejectsParentLimitBeforeLookingUpExistingRelation() {
		registerMembers();
		when(relations.countActiveParentsByChildId(CHILD)).thenReturn(2);

		assertError(FamilyErrorCode.FAMILY_RELATION_CHILD_PARENT_LIMIT_EXCEEDED);
		verify(relations, never()).findByParentIdAndChildId(PARENT, CHILD);
	}

	@Test
	void connect_rejectsAlreadyConnectedMembers() {
		registerMembers();
		when(relations.findByParentIdAndChildId(PARENT, CHILD))
			.thenReturn(Optional.of(FamilyRelation.connect(PARENT, CHILD)));

		assertError(FamilyErrorCode.FAMILY_RELATION_ALREADY_EXISTS);
		verify(relations, never()).save(any());
	}

	@Test
	void connect_reusesDisconnectedRelation() {
		registerMembers();
		FamilyRelation relation = FamilyRelation.connect(PARENT, CHILD);
		relation.disconnect(CHILD);
		when(relations.findByParentIdAndChildId(PARENT, CHILD)).thenReturn(Optional.of(relation));

		FamilyRelationResult result = service.connect(COMMAND);

		assertEquals(RelationStatus.CONNECTED, relation.getStatus());
		assertEquals(new FamilyRelationResult(relation.getId(), 1L, 2L, RelationStatus.CONNECTED), result);
		verify(relations, never()).save(any());
	}

	@Test
	void connect_propagatesDuplicateErrorFromPersistence() {
		registerMembers();
		when(relations.save(any())).thenThrow(BaseException.from(FamilyErrorCode.FAMILY_RELATION_ALREADY_EXISTS));

		assertError(FamilyErrorCode.FAMILY_RELATION_ALREADY_EXISTS);
	}

	private void registerMembers() {
		when(members.exists(PARENT)).thenReturn(true);
		when(members.exists(CHILD)).thenReturn(true);
	}

	private void assertError(FamilyErrorCode error) {
		BaseException exception = assertThrows(BaseException.class, () -> service.connect(COMMAND));
		assertEquals(error.getCode(), exception.getCode());
	}
}
