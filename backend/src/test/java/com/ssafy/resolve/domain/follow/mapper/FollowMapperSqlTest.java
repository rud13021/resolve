package com.ssafy.resolve.domain.follow.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** FollowMapper.xml 의 맞팔로우(followsMe) · 닉네임 검색 조건이 목록 · 개수 쿼리에 맞게 조립되는지 DB 없이 확인한다. */
class FollowMapperSqlTest {

    private static final String NAMESPACE = "com.ssafy.resolve.domain.follow.mapper.FollowMapper.";
    private static final String KEYWORD = "AND m.nickname LIKE CONCAT('%', ?, '%')";
    private static final String FOLLOWS_ME = "EXISTS (SELECT 1 FROM member_follow theirs "
            + "WHERE theirs.follower_id = m.member_id AND theirs.following_id = ?)";

    private static Configuration configuration;

    @BeforeAll
    static void loadMappers() throws Exception {
        configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.getTypeAliasRegistry().registerAliases("com.ssafy.resolve.domain");
        Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath:mapper/**/*.xml");
        for (Resource resource : resources) {
            try (InputStream in = resource.getInputStream()) {
                new XMLMapperBuilder(in, configuration, resource.getURI().toString(), configuration.getSqlFragments())
                        .parse();
            }
        }
        configuration.getMappedStatementNames();
    }

    private static BoundSql bound(String statement, Long viewerId, String keyword) {
        Map<String, Object> param = new HashMap<>();
        param.put("memberId", 1L);
        param.put("viewerId", viewerId);
        param.put("keyword", keyword);
        param.put("size", 20);
        param.put("offset", 0L);
        return configuration.getMappedStatement(NAMESPACE + statement).getBoundSql(param);
    }

    private static String sql(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")").trim();
    }

    private static List<String> params(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
    }

    @Test
    void 로그인했으면_목록에서_상대가_나를_팔로우하는지_함께_계산한다() {
        for (String statement : List.of("findFollowings", "findFollowers")) {
            assertThat(sql(bound(statement, 2L, null))).as(statement).contains(FOLLOWS_ME.replace("( ", "("));
        }
    }

    @Test
    void 비로그인이면_followsMe_는_FALSE_다() {
        for (String statement : List.of("findFollowings", "findFollowers")) {
            String sql = sql(bound(statement, null, null));
            assertThat(sql).as(statement).doesNotContain("theirs").contains("FALSE AS follows_me");
        }
    }

    @Test
    void 닉네임_검색은_목록과_검색_개수_쿼리에_모두_붙는다() {
        for (String statement : List.of("findFollowings", "findFollowers",
                "countFollowingsByKeyword", "countFollowersByKeyword")) {
            BoundSql boundSql = bound(statement, 2L, "수학");
            assertThat(sql(boundSql)).as(statement).contains(KEYWORD).contains("m.status <> 'INACTIVE'");
            assertThat(params(boundSql)).as(statement).contains("keyword");
        }
    }

    @Test
    void 검색어가_없으면_닉네임_조건이_붙지_않는다() {
        for (String statement : List.of("findFollowings", "findFollowers")) {
            assertThat(sql(bound(statement, 2L, null))).as(statement).doesNotContain("LIKE");
        }
    }
}
