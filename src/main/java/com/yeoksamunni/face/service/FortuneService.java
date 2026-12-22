package com.yeoksamunni.face.service;

import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.face.dto.AiFaceShape;
import com.yeoksamunni.face.dto.FaceRequest;
import com.yeoksamunni.face.dto.FortuneResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

// 재미로 보는 관상. 얼굴형과 비율은 AI가 재고, 풀이는 아래에 정해둔 문구에서 고름 (항상 긍정적인 말만)
@Service
@RequiredArgsConstructor
public class FortuneService {

    private static final String NOTICE = "재미로 보는 풀이예요. 과학적인 근거가 없고, 성격이나 미래를 판단하지 않아요.";

    // 얼굴형 → {제목, 풀이}
    private static final Map<String, String[]> SHAPES = Map.of(
            "둥근형", new String[]{"사람이 모이는 보름달상", "둥근 달처럼 주변을 편하게 해줘서, 어디서든 금방 친구가 생긴대요."},
            "타원형", new String[]{"흐름을 타는 강물상", "부드럽게 이어지는 선처럼, 상황에 맞춰 유연하게 길을 찾는대요."},
            "달걀형", new String[]{"어디서나 빛나는 진주상", "균형 잡힌 선처럼 무엇이든 고르게 잘 해내는 기운이래요."},
            "하트형", new String[]{"아이디어가 샘솟는 별상", "넓은 이마에 생각이 가득해서, 새로운 일을 시작할 때 운이 붙는대요."},
            "긴형", new String[]{"멀리 보는 소나무상", "곧게 뻗은 선처럼 꾸준함이 무기라서, 시간이 지날수록 빛난대요."},
            "사각형", new String[]{"든든한 바위상", "단단한 턱선처럼 한번 정한 일은 끝까지 해내는 기운이래요."},
            "다이아몬드형", new String[]{"무대에 서는 보석상", "또렷한 선처럼 존재감이 있어서, 사람들 앞에 설 때 운이 트인대요."});

    private final AiEngineClient aiEngineClient;

    public FortuneResponse read(FaceRequest request) {
        AiFaceShape face = aiEngineClient.faceShape(request.image(), request.landmarks());
        if (!face.frontal()) {
            throw new BadRequestException(face.retake());
        }

        String shape = face.faceShape().shape();
        String[] text = SHAPES.getOrDefault(shape, SHAPES.get("달걀형"));
        return new FortuneResponse(shape, text[0], text[1], readings(face.features()), NOTICE);
    }

    // 기준값은 재미로 나누려고 임의로 정한 값
    private List<FortuneResponse.Reading> readings(Map<String, Double> f) {
        return List.of(
                new FortuneResponse.Reading("눈", f.get("eye_tilt") >= 5
                        ? "눈꼬리가 올라가 있어 기회를 빨리 알아채는 눈이래요."
                        : "눈매가 순해서 믿고 기대는 사람이 많은 눈이래요."),
                new FortuneResponse.Reading("코", f.get("nose_width") >= 1
                        ? "콧방울에 복이 담겨 들어온 재물을 잘 지키는 코래요."
                        : "콧날이 산뜻해서 좋은 것을 고르는 안목이 있는 코래요."),
                new FortuneResponse.Reading("입", f.get("mouth_corner") >= 0
                        ? "입꼬리가 올라가 있어 웃을 일이 따라오는 입이래요."
                        : "입매가 차분해서 한마디에 무게가 실리는 입이래요."));
    }
}
