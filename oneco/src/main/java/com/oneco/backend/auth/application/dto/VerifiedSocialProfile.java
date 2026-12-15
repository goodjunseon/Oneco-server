package com.oneco.backend.auth.application.dto;

import com.oneco.backend.auth.application.SocialSubject;

public record VerifiedSocialProfile(SocialSubject subject, String nickname, String profileImageUrl) {
}
