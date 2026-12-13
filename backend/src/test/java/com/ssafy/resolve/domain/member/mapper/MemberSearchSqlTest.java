package com.ssafy.resolve.domain.member.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** 회원 검색 SQL: 탈퇴 · 정지 회원 제외, 목록 · 개수 같은 조건, 팔로우 관계를 한 쿼리에서 계산하는지 DB 없이 확인한다. */
class MemberSearchSqlTest {

    private static final String NAMESPACE = "com.ssafy.resolve.domain.member.mapper.MemberMapper.";
    private static Configuration configuration;

    @BeforeAll
    static void loadMappers() throws Exception {
        configuration = new Configuration();
        configuration.getTypeAliasRegistry().registerAliases("com.ssafy.resolve.domain");
        for (Resource resource : new PathMatchingResourcePatternResolver().getResources("classpath:mapper/**/*.xml")) {
            try (InputStream in = resource.getInputStream()) {
                new XMLMapperBuilder(in, configuration, resource.getURI().toString(), configuration.getSqlFragments())
                        .parse();
            }
        }
        configuration.getMappedStatementNames();
    }

    private static String sql(String statement, Long viewerId) {
        Map<String, Object> param = new HashMap<>();
        param.put("keyword", "수학");
        param.put("likeKeyword", "수학");
        param.put("viewerId", viewerId);
        param.put("size", 20);
        param.put("offset", 0L);
        return configuration.getMappedStatement(NAMESPACE + statement).getBoundSql(param).getSql()
                .replaceAll("\\s+", " ");
    }

    @Test
    void 목록과_개수_모두_활성_회원만_닉네임으로_찾는다() {
        for (String statement : new String[] {"searchByNickname", "countByNickname"}) {
            assertThat(sql(statement, 1L)).as(statement)
                    .contains("WHERE m.status = 'ACTIVE' AND m.nickname LIKE CONCAT('%', ?, '%')");
        }
    }

    @Test
    void 팔로워_수는_탈퇴_회원을_빼고_세며_팔로우_관계는_한_쿼리에서_계산한다() {
        assertThat(sql("searchByNickname", 1L))
                .contains("WHERE f.following_id = m.member_id AND fm.status <> 'INACTIVE') AS follower_count")
                .contains("AS followed_by_me")
                .contains("AS follows_me");
    }

    @Test
    void 비로그인이면_팔로우_관계는_모두_FALSE_다() {
        assertThat(sql("searchByNickname", null))
                .contains("FALSE AS followed_by_me, FALSE AS follows_me")
                .doesNotContain("mine.")
                .doesNotContain("theirs.");
    }
}
