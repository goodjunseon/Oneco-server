package com.oneco.backend.member.domain;

import com.oneco.backend.global.entity.BaseTimeEntity;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.exception.constant.MemberErrorCode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "member")
public class Member extends BaseTimeEntity {


	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name= "family_role", nullable = true, length = 50)
	private FamilyRole familyRole;

	@Enumerated(EnumType.STRING)
	@Column(name = "system_role", nullable = false, length = 50)
	private SystemRole systemRole;

	@Column(name = "name", nullable = true, length = 50)
	private String name;

	@Column(name="nickname", nullable = true, length = 50, unique = true)
	private String nickname;

	@Column(name="email", nullable = true, unique = true, length = 255)
	private String email;

	@Enumerated(EnumType.STRING)
	@Column(name="status",nullable = false)
	private MemberStatus status;

	@Column(name = "profile_image_url", length = 255)
	private String profileImageUrl;

	public static Member createForOnboarding(String profileImageUrl, String nickname,SystemRole systemRole){
		Member member = new Member();
		member.nickname = nickname;
		member.profileImageUrl =profileImageUrl;
		member.status = MemberStatus.ONBOARDING;
		member.systemRole = systemRole;
		return member;
	}

	public void completeOnboarding(FamilyRole familyRole) {
		if (status != MemberStatus.ONBOARDING) {
			throw BaseException.from(MemberErrorCode.ONBOARDING_NOT_ALLOWED);
		}
		if (familyRole == null) {
			throw BaseException.from(MemberErrorCode.INVALID_ONBOARDING_DATA);
		}

		this.familyRole = familyRole;
		this.status = MemberStatus.ACTIVE;
	}
}
