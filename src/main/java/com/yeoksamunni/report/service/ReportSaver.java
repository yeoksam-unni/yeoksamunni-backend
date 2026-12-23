package com.yeoksamunni.report.service;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.Report;
import com.yeoksamunni.report.dto.ReportProcedure;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 리포트 본체, 편집 기록, 추천 시술을 한 트랜잭션으로 저장
// (AI 응답을 기다리는 동안 DB 연결을 잡고 있지 않으려고 ReportServiceImpl에서 분리)
@Component
@RequiredArgsConstructor
public class ReportSaver {

    private final ReportDao reportDao;

    // requestKey가 있으면 키 완료 처리도 같이 커밋 (저장만 되고 서버가 죽으면 재시도 때 하나 더 생기므로)
    @Transactional
    public Long save(Report report, List<EditItem> edits, List<ReportProcedure> procedures, String requestKey) {
        reportDao.insertReport(report);     // report.id가 채워짐
        reportDao.insertEdits(report.getId(), edits);
        if (!procedures.isEmpty()) {
            reportDao.insertProcedures(report.getId(), procedures);
        }
        if (requestKey != null && reportDao.finishRequest(report.getMemberId(), requestKey, report.getId()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "REQUEST_ALREADY_DONE",
                    "이미 만들어진 리포트예요. 내 리포트에서 확인해 주세요.");     // 방금 저장한 것은 롤백됨
        }
        return report.getId();
    }
}
