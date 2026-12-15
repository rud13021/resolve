package com.ssafy.resolve.domain.board.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
import java.io.InputStream;
import java.util.List;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * 커뮤니티 "팔로잉" 피드 조건 (GET /api/boards?following=true).
 * BoardMapper.xml 의 목록 · 개수 쿼리가 같은 조건(searchWhere)을 쓰는지, followerId 를 #{} 로 바인딩하는지 DB 없이 확인한다.
 */
class BoardMapperFollowingFeedTest {

    private static final String NAMESPACE = "com.ssafy.resolve.domain.board.mapper.BoardMapper.";
    // 다른 조건이 없으면 <where> 가 앞의 AND 를 떼므로, AND 없이 비교한다.
    private static final String FEED_CONDITION = "b.member_id IN ( SELECT f.following_id FROM member_follow f "
            + "JOIN member fm ON fm.member_id = f.following_id WHERE f.follower_id = ? AND fm.status = 'ACTIVE' )";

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
        configuration.getMappedStatementNames(); // 다른 namespace 참조까지 조립
    }

    private static BoundSql bound(String statement, BoardSearchCondition condition) {
        return configuration.getMappedStatement(NAMESPACE + statement).getBoundSql(condition);
    }

    private static String sql(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").trim();
    }

    private static List<String> params(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
    }

    @Test
    void following_이면_목록과_개수_쿼리_모두_팔로우한_활성_회원의_글로_좁힌다() {
        BoardSearchCondition condition = new BoardSearchCondition(null, null, null, 7L, "latest", 20, 0);

        for (String statement : List.of("findAll", "countAll")) {
            BoundSql boundSql = bound(statement, condition);
            assertThat(sql(boundSql)).as(statement).contains(FEED_CONDITION);
            assertThat(params(boundSql)).as(statement).contains("followerId");
        }
    }

    @Test
    void following_이_아니면_팔로우_조건이_붙지_않는다() {
        BoardSearchCondition condition = new BoardSearchCondition(null, null, null, null, "latest", 20, 0);

        for (String statement : List.of("findAll", "countAll")) {
            BoundSql boundSql = bound(statement, condition);
            assertThat(sql(boundSql)).as(statement).doesNotContain("member_follow");
            assertThat(params(boundSql)).as(statement).doesNotContain("followerId");
        }
    }

    @Test
    void 게시판_유형_키워드와_함께_쓸_수_있다() {
        BoardSearchCondition condition = new BoardSearchCondition("QUESTION", null, "미분", 7L, "latest", 20, 40);

        BoundSql list = bound("findAll", condition);
        assertThat(sql(list))
                .contains("b.board_type = ?")
                .contains("b.title LIKE CONCAT('%', ?, '%')")
                .contains(FEED_CONDITION)
                .contains("LIMIT ? OFFSET ?");
        assertThat(params(list)).containsExactly("boardType", "keyword", "keyword", "followerId", "size", "offset");
        assertThat(params(bound("countAll", condition))).containsExactly("boardType", "keyword", "keyword", "followerId");
    }
}
