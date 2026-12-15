package com.oneco.backend.family;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.oneco.backend.family.application.dto.command.AcceptInvitationCommand;
import com.oneco.backend.family.application.dto.command.ConnectFamilyRelationCommand;
import com.oneco.backend.family.application.dto.command.IssueInvitationCommand;
import com.oneco.backend.family.application.dto.result.FamilyRelationResult;
import com.oneco.backend.family.application.dto.result.IssueInvitationResult;
import com.oneco.backend.family.application.port.in.ConnectFamilyRelationUseCase;
import com.oneco.backend.family.application.port.out.InvitationCodeGenerator;
import com.oneco.backend.family.application.port.out.InvitationCodeStorePort;
import com.oneco.backend.family.application.port.out.MemberLookupPort;
import com.oneco.backend.family.application.service.AcceptInvitationService;
import com.oneco.backend.family.application.service.IssueInvitationService;
import com.oneco.backend.family.domain.exception.constant.FamilyErrorCode;
import com.oneco.backend.family.domain.relation.RelationStatus;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;

class InvitationServiceTest {

	private static final MemberId PARENT = MemberId.of(1L);
	private static final MemberId CHILD = MemberId.of(2L);
	private static final String CODE = "ONECO123";

	private final InvitationCodeStorePort store = mock(InvitationCodeStorePort.class);
	private final InvitationCodeGenerator generator = mock(InvitationCodeGenerator.class);
	private final MemberLookupPort members = mock(MemberLookupPort.class);
	private final ConnectFamilyRelationUseCase connect = mock(ConnectFamilyRelationUseCase.class);
	private final IssueInvitationService issue = new IssueInvitationService(generator, store, members);
	private final AcceptInvitationService accept = new AcceptInvitationService(store, members, connect);

	@Test
	void issue_savesCodeForInviterWithOneDayTtl() {
		when(members.exists(PARENT)).thenReturn(true);
		when(generator.generate()).thenReturn(CODE);

		assertEquals(new IssueInvitationResult(CODE, 86_400), issue.issue(new IssueInvitationCommand(1L)));
		verify(store).save(CODE, PARENT, Duration.ofDays(1));
	}

	@Test
	void issue_reusesExistingCodeAndDoesNotResetTheTtl() {
		when(members.exists(PARENT)).thenReturn(true);
		when(store.findCodeByInviterId(PARENT)).thenReturn(Optional.of(CODE));
		when(store.getRemainingSeconds(CODE)).thenReturn(Optional.of(123L)).thenReturn(Optional.empty());

		assertEquals(new IssueInvitationResult(CODE, 123), issue.issue(new IssueInvitationCommand(1L)));
		assertEquals(new IssueInvitationResult(CODE, 86_400), issue.issue(new IssueInvitationCommand(1L)));
		verifyNoInteractions(generator);
		verify(store, never()).save(anyString(), any(), any());
	}

	@Test
	void accept_missingOrExpiredCodeReturnsTheOriginalErrorBeforeRoleLookup() {
		BaseException exception = assertThrows(BaseException.class,
			() -> accept.accept(new AcceptInvitationCommand(CODE, 2L)));

		assertEquals(FamilyErrorCode.FAMILY_INVITATION_CODE_INVALID.getCode(), exception.getCode());
		verifyNoInteractions(members, connect);
	}

	@Test
	void accept_rejectsSelfInvitationBeforeRoleLookup() {
		when(store.findInviterId(CODE)).thenReturn(Optional.of(PARENT));

		BaseException exception = assertThrows(BaseException.class,
			() -> accept.accept(new AcceptInvitationCommand(CODE, 1L)));

		assertEquals(FamilyErrorCode.FAMILY_RELATION_INVALID_SAME_MEMBER.getCode(), exception.getCode());
		verifyNoInteractions(members, connect);
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void accept_normalizesParentAndChildRegardlessOfInviterRole(boolean parentInvites) {
		MemberId inviter = parentInvites ? PARENT : CHILD;
		MemberId invitee = parentInvites ? CHILD : PARENT;
		when(store.findInviterId(CODE)).thenReturn(Optional.of(inviter));
		when(members.isParent(PARENT)).thenReturn(true);
		when(members.isChild(CHILD)).thenReturn(true);
		FamilyRelationResult result = new FamilyRelationResult(7L, 1L, 2L, RelationStatus.CONNECTED);
		when(connect.connect(new ConnectFamilyRelationCommand(1L, 2L))).thenReturn(result);

		assertEquals(result, accept.accept(new AcceptInvitationCommand(CODE, invitee.getValue())));
	}

	@Test
	void accept_rejectsTwoParentsWithTheOriginalError() {
		when(store.findInviterId(CODE)).thenReturn(Optional.of(PARENT));
		when(members.isParent(PARENT)).thenReturn(true);

		BaseException exception = assertThrows(BaseException.class,
			() -> accept.accept(new AcceptInvitationCommand(CODE, 2L)));

		assertEquals(FamilyErrorCode.FAMILY_RELATION_CONNECT_INVALID.getCode(), exception.getCode());
		verifyNoInteractions(connect);
	}
}
