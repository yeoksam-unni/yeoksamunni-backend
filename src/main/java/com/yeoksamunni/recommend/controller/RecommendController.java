package com.yeoksamunni.recommend.controller;

import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.RecommendRequest;
import com.yeoksamunni.recommend.dto.RecommendResponse;
import com.yeoksamunni.recommend.service.RecommendService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 결과 화면 미리보기용. 저장은 POST /api/reports
@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendController {

    private final RecommendService recommendService;

    @PostMapping
    public RecommendResponse recommend(@Valid @RequestBody RecommendRequest request) {
        Budget budget = request.budget() == null ? Budget.EFFECT : request.budget();
        return new RecommendResponse(budget, recommendService.recommend(request.edits(), budget));
    }
}
