package com.yeoksamunni.report.dao;

import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.report.dto.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReportDao {

    int insertReport(Report report);

    int insertEdits(@Param("reportId") Long reportId, @Param("edits") List<EditItem> edits);

    int insertProcedures(@Param("reportId") Long reportId, @Param("items") List<ReportProcedure> items);

    List<ReportListRow> selectByMember(Long memberId);

    // 본인 리포트만 (남의 것이면 null)
    Report selectByIdAndMember(@Param("id") Long id, @Param("memberId") Long memberId);

    List<ReportEditRow> selectEdits(Long reportId);

    List<ReportProcedureRow> selectProcedures(Long reportId);

    // null인 값은 바꾸지 않음
    int updateReport(@Param("id") Long id, @Param("memberId") Long memberId,
                     @Param("title") String title, @Param("memo") String memo);

    // 횟수(pursuit_retry)는 바꾸지 않음
    int updatePursuit(Report report);

    // 한도 안일 때만 +1 (0이면 한도 초과)
    int increasePursuitRetry(@Param("id") Long id, @Param("memberId") Long memberId, @Param("limit") int limit);

    int decreasePursuitRetry(Long id);

    List<ReportQuestion> selectQuestions(Long reportId);

    int insertQuestions(@Param("reportId") Long reportId, @Param("questions") List<ReportQuestion> questions);

    int deleteQuestions(Long reportId);

    // report_edit, report_procedure는 ON DELETE CASCADE로 같이 삭제
    int delete(@Param("id") Long id, @Param("memberId") Long memberId);
}
