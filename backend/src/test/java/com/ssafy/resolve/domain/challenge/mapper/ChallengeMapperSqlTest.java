package com.ssafy.resolve.domain.challenge.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.challenge.dto.ChallengeSearchCondition;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** 챌린지 매퍼 SQL 이 설계(§5-3 ~ §5-5, §6-4)대로 조립되는지 DB 없이 확인한다. (T-M4, T-P12, T-P24) */
class ChallengeMapperSqlTest {

    private static final String CHALLENGE = "com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper.";
    private static final String PROGRESS = "com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper.";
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

    private static String sql(String statement, Object param) {
        return configuration.getMappedStatement(statement).getBoundSql(param).getSql()
                .replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")").trim();
    }

    private static Map<String, Object> params(Object... kv) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }

    @Test
    void 대상_챌린지는_공유_잠금_참여_행은_배타_잠금_challenge_id_순() {
        String challenges = sql(PROGRESS + "lockActiveChallenges", params("memberId", 1L, "today", LocalDate.now(),
                "goalTypes", List.of("SOLVE_COUNT", "STUDY_DAYS"), "category", "기하"));
        assertThat(challenges)
                .contains("cp.status = 'IN_PROGRESS'")
                .contains("? BETWEEN c.start_date AND c.end_date")
                .contains("c.goal_type IN (? , ?)")
                .contains("(c.category = '전체' OR c.category = ?)")
                .endsWith("ORDER BY c.challenge_id FOR SHARE");

        String participants = sql(PROGRESS + "lockMyParticipations",
                params("memberId", 1L, "challengeIds", List.of(3L, 5L)));
        assertThat(participants).contains("status = 'IN_PROGRESS'").endsWith("ORDER BY challenge_id FOR UPDATE");
    }

    @Test
    void 원장은_INSERT_IGNORE_로만_넣고_진행도_UPDATE_는_단일_테이블이다() {
        assertThat(sql(PROGRESS + "insertProgressIgnore", params("participantId", 1L, "unitKey", "P:1",
                "activityDate", LocalDate.now(), "sourceDetailId", 1L)))
                .startsWith("INSERT IGNORE INTO challenge_progress_log");
        assertThat(sql(PROGRESS + "insertProgressUnitsIgnore", params("participantId", 1L,
                "units", List.of(new ProgressUnit("P:1", LocalDate.now(), 1L), new ProgressUnit("P:2", null, 2L)))))
                .startsWith("INSERT IGNORE INTO challenge_progress_log")
                .contains("VALUES (?, ?, ?, ?) , (?, ?, ?, ?)");
        String update = sql(PROGRESS + "updateProgress", params("participantId", 1L));
        assertThat(update).startsWith("UPDATE challenge_participant SET")
                .doesNotContain("JOIN")
                .endsWith("WHERE participant_id = ? AND status = 'IN_PROGRESS'");
        assertThat(sql(PROGRESS + "countProgress", params("participantId", 1L))).endsWith("FOR SHARE");
    }

    // T-P12 (영역 필터) · T-P24 (참여 전 기록 제외: from 이 counting_since 기준으로 들어간다)
    @Test
    void 백필과_출석_집계는_기간_영역_정답_조건을_붙인다() {
        LocalDateTime from = LocalDateTime.now();
        String correctInArea = sql(PROGRESS + "findProblemUnits", params("memberId", 1L, "from", from,
                "to", from.plusDays(1), "correctOnly", true, "category", "기하"));
        assertThat(correctInArea)
                .contains("JOIN math_problems p ON p.problem_id = d.problem_id")
                .contains("d.solved_at >= ? AND d.solved_at < ?")
                .contains("AND d.is_correct = 1")
                .contains("AND p.category = ?")
                .contains("GROUP BY d.problem_id");
        String allAreas = sql(PROGRESS + "findProblemUnits", params("memberId", 1L, "from", from,
                "to", from, "correctOnly", false, "category", null));
        assertThat(allAreas).doesNotContain("math_problems").doesNotContain("is_correct");

        String days = sql(PROGRESS + "findDayUnits", params("memberId", 1L, "from", from, "to", from,
                "category", null, "dailyMin", 3));
        assertThat(days).contains("GROUP BY DATE(d.solved_at) HAVING COUNT(DISTINCT d.problem_id) >= ?");
        // only_full_group_by: 바깥 SELECT 는 안쪽에서 묶은 날짜만 쓴다 (CONCAT(DATE(...)) 를 바로 쓰면 1055 오류)
        assertThat(days).startsWith("SELECT CONCAT('D:', x.day) AS unit_key, x.day AS activity_date");
        assertThat(sql(PROGRESS + "countDistinctProblemsOn", params("memberId", 1L, "from", from, "to", from,
                "category", null))).contains("COUNT(DISTINCT d.problem_id)").contains("d.solved_at < ?");
    }

    @Test
    void 삭제_참여_경로의_잠금_순서() {
        assertThat(sql(CHALLENGE + "lockForUpdate", params("challengeId", 1L))).endsWith("FOR UPDATE");
        assertThat(sql(CHALLENGE + "lockForShare", params("challengeId", 1L))).endsWith("FOR SHARE");
        assertThat(sql(CHALLENGE + "lockParticipant", params("challengeId", 1L, "memberId", 2L))).endsWith("FOR UPDATE");
        assertThat(sql(CHALLENGE + "countOtherContributorsForUpdate", params("challengeId", 1L, "creatorId", 2L)))
                .contains("member_id <> ? AND current_count > 0")
                .doesNotContain("status")   // DROPPED 도 기여로 센다
                .endsWith("FOR UPDATE");
        assertThat(sql(CHALLENGE + "countSeatsForShare", params("challengeId", 1L)))
                .contains("cp.status IN ('IN_PROGRESS', 'COMPLETED')")
                .contains("pm.status <> 'INACTIVE'")
                .endsWith("FOR SHARE");
        assertThat(sql(CHALLENGE + "rejoinParticipant", params("participantId", 1L, "now", LocalDateTime.now())))
                .contains("counting_since = ?").contains("dropped_at = NULL").endsWith("status = 'DROPPED'");
    }

    // T-L2 · T-L4
    @Test
    void 목록은_공식_먼저_단계별_정렬_랭킹은_DROPPED_탈퇴_제외() {
        ChallengeSearchCondition ongoing = new ChallengeSearchCondition("ONGOING", LocalDate.now(), "기하",
                "CORRECT_COUNT", null, null, 7L, 20, 0);
        String list = sql(CHALLENGE + "findAll", ongoing);
        assertThat(list)
                .contains("c.start_date <= ? AND c.end_date >= ?")
                .contains("AND c.category = ?")
                .contains("AND c.goal_type = ?")
                .contains("LEFT JOIN challenge_participant mine")
                .contains("CASE WHEN m.status = 'INACTIVE' THEN '탈퇴한 회원' ELSE m.nickname END AS creator_nickname")
                .contains("ORDER BY c.is_official DESC, c.end_date ASC,");
        ChallengeSearchCondition joined = new ChallengeSearchCondition(null, LocalDate.now(), null, null, 7L,
                "COMPLETED", 7L, 100, 0);
        assertThat(sql(CHALLENGE + "countAll", joined))
                .contains("jp.member_id = ? AND jp.status = ?")
                .doesNotContain("start_date");
        ChallengeSearchCondition anonymous = new ChallengeSearchCondition("ENDED", LocalDate.now(), null, null,
                null, null, null, 20, 0);
        assertThat(sql(CHALLENGE + "findAll", anonymous))
                .doesNotContain("mine")
                .contains("ORDER BY c.is_official DESC, c.end_date DESC,");

        String ranking = sql(CHALLENGE + "findRanking", params("challengeId", 1L, "viewerId", null, "limit", 50));
        assertThat(ranking)
                .contains("RANK() OVER (ORDER BY cp.current_count DESC, COALESCE(cp.completed_at, '9999-12-31') ASC)")
                .contains("cp.status IN ('IN_PROGRESS', 'COMPLETED')")
                .contains("pm.status <> 'INACTIVE'")
                .contains("FALSE AS followed_by_me, FALSE AS follows_me")
                .endsWith("ORDER BY ranked.`rank` ASC, ranked.joined_at ASC, ranked.member_id ASC LIMIT ?");
    }

    // T-P10 (P3 수정): 이미 극복한 오답은 0행 → 챌린지에 다시 반영하지 않는다. 옛 자동 증가 SQL 은 사라졌다.
    @Test
    void 극복_처리는_처음_한_번만_1행이고_옛_자동_증가_SQL_은_없다() {
        assertThat(sql("com.ssafy.resolve.domain.study.mapper.WrongNoteMapper.markResolved", params("detailId", 1L)))
                .isEqualTo("UPDATE study_log_detail SET is_resolved = 1 WHERE detail_id = ? AND is_resolved = 0");
        assertThat(configuration.getMappedStatementNames())
                .noneMatch(name -> name.contains("incrementActiveChallengeProgress"));
    }
}
