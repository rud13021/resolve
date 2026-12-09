package com.ssafy.resolve.domain.auth.verification;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EmailVerificationMapper {

    int insert(EmailVerification verification);

    /** 이 이메일 · 용도로 가장 최근에 보낸 인증번호. 없으면 null */
    EmailVerification findLatest(@Param("email") String email, @Param("purpose") VerificationPurpose purpose);

    int deleteByEmailAndPurpose(@Param("email") String email, @Param("purpose") VerificationPurpose purpose);

    int increaseAttemptCount(@Param("verificationId") Long verificationId);

    int markVerified(@Param("verificationId") Long verificationId, @Param("verifiedAt") LocalDateTime verifiedAt);
}
