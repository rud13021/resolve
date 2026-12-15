package com.ssafy.resolve.domain.board.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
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

/**
 * F1314 게시글 좋아요 SQL — 목록 · 상세의 likeCount(탈퇴 회원 제외), 상세의 likedByMe(EXISTS, 같은 쿼리),
 * 목록 정렬(sort=likes, 공지 고정), 내가 좋아요한 글 쿼리를 DB 없이 BoundSql 로 확인한다.
 */
class BoardMapperLikeTest {

    private static final String BOARD = "com.ssafy.resolve.domain.board.mapper.BoardMapper.";
    private static final String LIKE = "com.ssafy.resolve.domain.board.mapper.BoardLikeMapper.";
    private static final String LIKE_COUNT = "(SELECT COUNT(*) FROM board_like bl JOIN member lm ON lm.member_id = bl.member_id "
            + "WHERE bl.board_id = b.board_id AND lm.status <> 'INACTIVE')";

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

    private static BoundSql bound(String statement, Object parameter) {
        return configuration.getMappedStatement(statement).getBoundSql(parameter);
    }

    private static String sql(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")").trim();
    }

    private static List<String> params(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
    }

    private static Map<String, Object> detailParam(Long loginMemberId) {
        Map<String, Object> param = new HashMap<>();
        param.put("boardId", 10L);
        param.put("loginMemberId", loginMemberId);
        return param;
    }

    private static BoardSearchCondition condition(String sort) {
        return new BoardSearchCondition("QUESTION", 5L, "미분", 7L, sort, 20, 40);
    }

    // ── likeCount ──

    @Test
    void 목록과_상세는_탈퇴_회원을_뺀_좋아요_수를_서브쿼리로_센다() {
        assertThat(sql(bound(BOARD + "findAll", condition("latest")))).contains(LIKE_COUNT + " AS like_count");
        assertThat(sql(bound(BOARD + "findDetailById", detailParam(1L)))).contains(LIKE_COUNT + " AS like_count");
        // 좋아요 응답의 다시 센 값도 같은 식이다.
        assertThat(sql(bound(LIKE + "countByBoardId", Map.of("boardId", 10L)))).contains(LIKE_COUNT);
    }

    @Test
    void 목록은_댓글_수와_좋아요_수를_함께_매핑한다() {
        assertThat(configuration.getResultMap(BOARD + "boardSummaryMap").getConstructorResultMappings())
                .extracting("column")
                .contains("comment_count", "like_count");
        assertThat(configuration.getResultMap(BOARD + "boardDetailMap").getConstructorResultMappings())
                .extracting("column")
                .contains("like_count", "liked_by_me");
    }

    // ── likedByMe ──

    @Test
    void 로그인하면_likedByMe_를_같은_쿼리에서_EXISTS_로_계산한다() {
        BoundSql boundSql = bound(BOARD + "findDetailById", detailParam(1L));

        assertThat(sql(boundSql)).contains("EXISTS (SELECT 1 FROM board_like ml "
                + "WHERE ml.board_id = b.board_id AND ml.member_id = ?) AS liked_by_me");
        assertThat(params(boundSql)).containsExactly("loginMemberId", "boardId");
    }

    @Test
    void 비로그인이면_likedByMe_는_FALSE_다() {
        BoundSql boundSql = bound(BOARD + "findDetailById", detailParam(null));

        assertThat(sql(boundSql)).contains("FALSE AS liked_by_me").doesNotContain("board_like ml");
        assertThat(params(boundSql)).containsExactly("boardId");
    }

    // ── 정렬 ──

    @Test
    void 최신순은_공지_다음_최신순이다() {
        assertThat(sql(bound(BOARD + "findAll", condition("latest"))))
                .contains("ORDER BY b.is_notice DESC, b.created_at DESC, b.board_id DESC LIMIT ? OFFSET ?");
    }

    @Test
    void 인기순은_공지를_맨_위에_두고_좋아요_많은_순_같으면_최신순이다() {
        BoundSql boundSql = bound(BOARD + "findAll", condition("likes"));

        assertThat(sql(boundSql))
                .contains("ORDER BY b.is_notice DESC, like_count DESC, b.created_at DESC, b.board_id DESC LIMIT ? OFFSET ?");
        // 기존 필터(유형 · 문제 · 키워드 · 팔로잉)와 함께 쓴다.
        assertThat(params(boundSql))
                .containsExactly("boardType", "problemId", "keyword", "keyword", "followerId", "size", "offset");
    }

    @Test
    void 개수_쿼리는_정렬과_상관없다() {
        assertThat(sql(bound(BOARD + "countAll", condition("likes"))))
                .isEqualTo(sql(bound(BOARD + "countAll", condition("latest"))))
                .doesNotContain("ORDER BY");
    }

    // ── 내가 좋아요한 글 ──

    @Test
    void 내가_좋아요한_글은_숨긴_글을_빼고_좋아요한_최근순이다() {
        Map<String, Object> param = Map.of("memberId", 1L, "size", 20, "offset", 0L);

        BoundSql list = bound(LIKE + "findLikedBoards", param);
        assertThat(sql(list))
                .contains("FROM board_like l JOIN board b ON b.board_id = l.board_id")
                .contains("WHERE l.member_id = ? AND b.is_hidden = 0")
                .contains(LIKE_COUNT + " AS like_count")
                .contains("ORDER BY l.created_at DESC, l.like_id DESC LIMIT ? OFFSET ?");
        assertThat(params(list)).containsExactly("memberId", "size", "offset");
        assertThat(configuration.getMappedStatement(LIKE + "findLikedBoards").getResultMaps().get(0).getId())
                .isEqualTo(BOARD + "boardSummaryMap");

        assertThat(sql(bound(LIKE + "countLikedBoards", param)))
                .contains("WHERE l.member_id = ? AND b.is_hidden = 0");
    }
}
