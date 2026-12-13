package com.ssafy.resolve.domain.board.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * 매퍼 XML 이 DB 없이 파싱 · 조립되는지 확인한다 (QA 항목 D).
 * CommentMapper 가 BoardMapper 의 sql "writerNickname" 을 다른 namespace 에서 include 하므로, 그 결과 SQL 을 검사한다.
 */
class MapperXmlLoadTest {

    @Test
    void 모든_매퍼_XML_이_로드되고_댓글_조회가_작성자_닉네임_sql_을_재사용한다() throws Exception {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.getTypeAliasRegistry().registerAliases("com.ssafy.resolve.domain");

        Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath:mapper/**/*.xml");
        assertThat(resources).isNotEmpty();
        for (Resource resource : resources) {
            try (InputStream in = resource.getInputStream()) {
                new XMLMapperBuilder(in, configuration, resource.getURI().toString(), configuration.getSqlFragments())
                        .parse();
            }
        }
        // getMappedStatementNames() 는 다른 namespace 를 참조해 미뤄 둔 statement · resultMap 을 모두 조립하고,
        // 참조를 풀지 못하면 IncompleteElementException 을 던진다.
        assertThat(configuration.getMappedStatementNames())
                .contains("com.ssafy.resolve.domain.board.mapper.CommentMapper.findByBoardId");

        String commentSql = configuration
                .getMappedStatement("com.ssafy.resolve.domain.board.mapper.CommentMapper.findByBoardId")
                .getBoundSql(java.util.Map.of("boardId", 1L)).getSql().replaceAll("\\s+", " ");
        String boardSql = configuration
                .getMappedStatement("com.ssafy.resolve.domain.board.mapper.BoardMapper.findDetailById")
                .getBoundSql(1L).getSql().replaceAll("\\s+", " ");

        String writerNickname = "CASE WHEN m.status = 'INACTIVE' THEN '탈퇴한 회원' ELSE m.nickname END AS writer_nickname";
        assertThat(commentSql).contains(writerNickname);
        assertThat(boardSql).contains(writerNickname);
    }
}
