package com.ssafy.resolve.domain.board.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** 댓글 목록의 writerFollowedByMe 가 목록 쿼리 한 번 안에서(EXISTS) 계산되는지 DB 없이 확인한다. */
class CommentMapperFollowTest {

    private static final String NAMESPACE = "com.ssafy.resolve.domain.board.mapper.CommentMapper.";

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
        param.put("boardId", 1L);
        param.put("commentId", 1L);
        param.put("viewerId", viewerId);
        BoundSql boundSql = configuration.getMappedStatement(NAMESPACE + statement).getBoundSql(param);
        return boundSql.getSql().replaceAll("\\s+", " ");
    }

    @Test
    void 로그인했으면_같은_쿼리_안에서_작성자_팔로우_여부를_계산한다() {
        for (String statement : new String[] {"findByBoardId", "findResponseById"}) {
            assertThat(sql(statement, 7L)).as(statement)
                    .contains("m.member_id <> ?")
                    .contains("m.status <> 'INACTIVE'")
                    .contains("EXISTS (SELECT 1 FROM member_follow mf WHERE mf.follower_id = ? AND mf.following_id = m.member_id)")
                    .contains("AS writer_followed_by_me");
        }
    }

    @Test
    void 비로그인이면_FALSE_다() {
        assertThat(sql("findByBoardId", null)).contains("FALSE AS writer_followed_by_me").doesNotContain("member_follow");
    }
}
