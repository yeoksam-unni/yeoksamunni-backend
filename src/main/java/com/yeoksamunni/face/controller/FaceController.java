package com.yeoksamunni.face.controller;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.face.dto.FaceRequest;
import com.yeoksamunni.face.dto.FortuneResponse;
import com.yeoksamunni.face.service.AiEngineClient;
import com.yeoksamunni.face.service.FortuneService;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;

// 얼굴 분석·보정 (로그인 필요). 사진은 AI 서버로 넘기기만 하고 저장하지 않음
@RestController
@RequestMapping("/api/faces")
@RequiredArgsConstructor
public class FaceController {

    private final AiEngineClient aiEngineClient;
    private final FortuneService fortuneService;

    // 사진 → 얼굴 점 468개와 얼굴 주변만 자른 사진
    @PostMapping(value = "/analyze", produces = MediaType.APPLICATION_JSON_VALUE)
    public byte[] analyze(@RequestParam("photo") MultipartFile photo) {
        return aiEngineClient.analyze(photo);
    }

    // 편집 필터와 강도 → 보정한 사진. JSON이 커서 풀지 않고 그대로 전달
    @PostMapping(value = "/render", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public byte[] render(@RequestBody byte[] body) {
        return aiEngineClient.render(body);
    }

    // 추구미 사진 → 비슷해지는 필터 강도 (편집 시작값)
    @PostMapping(value = "/chugumi", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public byte[] startFromChugumi(@RequestBody byte[] body) {
        return aiEngineClient.startFromChugumi(body);
    }

    // 재미로 보는 관상
    @PostMapping("/fortune")
    public FortuneResponse fortune(@Valid @RequestBody FaceRequest request,
                                   @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember) {
        return fortuneService.read(request, loginMember.getGender());
    }
}
