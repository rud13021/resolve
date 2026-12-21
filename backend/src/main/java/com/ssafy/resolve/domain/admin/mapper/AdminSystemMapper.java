package com.ssafy.resolve.domain.admin.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminSystemMapper {

    /** DB 연결 확인 */
    @Select("SELECT 1")
    int ping();
}
