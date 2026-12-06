package com.ssafy.resolve.domain.follow.dto;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;

/**
 * 팔로우 목록 종류. FOLLOWING = 내가 팔로우하는 회원, FOLLOWER = 나를 팔로우하는 회원
 */
public enum FollowType {
    FOLLOWING, FOLLOWER;

    public static FollowType from(String value) {
        if (value == null || value.isBlank()) {
            return FOLLOWING;
        }
        for (FollowType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new BusinessException(ErrorCode.INVALID_FOLLOW_TYPE);
    }
}
