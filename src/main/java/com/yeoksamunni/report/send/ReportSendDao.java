package com.yeoksamunni.report.send;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportSendDao {

    // 이 회원의 발송 요청을 한 줄로 세움
    Long lockMember(Long memberId);

    // 오래 PENDING인 것(보내다가 서버가 꺼짐)은 FAILED로 봄
    ReportSend selectByKey(@Param("memberId") Long memberId, @Param("requestKey") String requestKey);

    // 보내는 중이거나 방금 보낸 것
    int countRecent(@Param("reportId") Long reportId, @Param("cooldownSeconds") int cooldownSeconds);

    // 24시간 동안 보낸 수. 실패는 빼고 셈
    int countToday(Long memberId);

    int insert(ReportSend send);

    int markSent(@Param("id") Long id, @Param("account") String account);

    int markFailed(Long id);

    // 24시간이 지났으면 null
    ReportSend selectByToken(String tokenHash);

    int deleteOld();
}
