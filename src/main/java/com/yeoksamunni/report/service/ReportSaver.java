package com.yeoksamunni.report.service;

import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.report.dao.ReportDao;
import com.yeoksamunni.report.dto.Report;
import com.yeoksamunni.report.dto.ReportProcedure;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 리포트 본체, 편집 기록, 추천 시술을 한 트랜잭션으로 저장
// (AI 응답을 기다리는 동안 DB 연결을 잡고 있지 않으려고 ReportServiceImpl에서 분리)
@Component
@RequiredArgsConstructor
public class ReportSaver {

    private final ReportDao reportDao;

    @Transactional
    public Long save(Report report, List<EditItem> edits, List<ReportProcedure> procedures) {
        reportDao.insertReport(report);     // report.id가 채워짐
        reportDao.insertEdits(report.getId(), edits);
        if (!procedures.isEmpty()) {
            reportDao.insertProcedures(report.getId(), procedures);
        }
        return report.getId();
    }
}
