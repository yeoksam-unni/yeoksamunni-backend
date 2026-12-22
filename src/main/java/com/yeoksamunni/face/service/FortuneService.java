package com.yeoksamunni.face.service;

import com.yeoksamunni.common.exception.AiEngineException;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.face.dto.AiFaceShape;
import com.yeoksamunni.face.dto.AiLookalike;
import com.yeoksamunni.face.dto.FaceRequest;
import com.yeoksamunni.face.dto.FortuneResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

// 재미로 보는 관상. 얼굴형과 비율은 AI가 재고, 풀이는 아래에 정해둔 문구에서 고름 (항상 긍정적인 말만)
@Slf4j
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

    // 닮은 연예인의 얼굴상 → 풀이. 연예인별 얼굴상은 AI 레포의 face/celeb_types.json에서 정함
    private static final Map<String, String> FACE_TYPES = Map.ofEntries(
            Map.entry("강아지상", "순하고 다정한 눈매라 처음 만나도 편하게 다가오게 하는 얼굴이래요."),
            Map.entry("고양이상", "또렷하고 시크한 눈매라 한번 보면 기억에 남는 얼굴이래요."),
            Map.entry("토끼상", "동그란 눈과 앞니 미소처럼 생기 있고 귀여운 얼굴이래요."),
            Map.entry("사슴상", "맑고 깊은 눈이라 차분하고 우아한 분위기의 얼굴이래요."),
            Map.entry("여우상", "날렵한 선이 매력이라 분위기를 바꿀 줄 아는 얼굴이래요."),
            Map.entry("사막여우상", "큰 눈과 갸름한 턱선이 어우러져 귀엽고도 세련된 얼굴이래요."),
            Map.entry("곰상", "푸근하고 듬직해서 곁에 있으면 든든한 얼굴이래요."),
            Map.entry("공룡상", "시원시원한 이목구비라 존재감이 큰 얼굴이래요."),
            Map.entry("뱀상", "길고 날렵한 눈매라 신비롭고 도도한 분위기의 얼굴이래요."),
            Map.entry("호랑이상", "강렬한 눈빛이라 카리스마가 느껴지는 얼굴이래요."),
            Map.entry("늑대상", "날카로운 눈매와 뚜렷한 선이 남다른 분위기를 만드는 얼굴이래요."),
            Map.entry("사자상", "풍성하고 당당한 인상이라 어디서든 눈에 띄는 얼굴이래요."),
            Map.entry("다람쥐상", "동글동글한 볼과 초롱한 눈이라 발랄하고 사랑스러운 얼굴이래요."),
            Map.entry("기니피그상", "오밀조밀한 이목구비라 볼수록 귀여운 얼굴이래요."),
            Map.entry("쥐상", "작고 또렷한 이목구비라 영리하고 재치 있어 보이는 얼굴이래요."),
            Map.entry("말상", "길쭉한 얼굴선이 시원해서 시원시원하고 믿음직한 얼굴이래요."),
            Map.entry("원숭이상", "표정이 풍부해서 유쾌하고 친근한 얼굴이래요."),
            Map.entry("개구리상", "큼직한 눈과 넓은 미소라 밝고 개성 있는 얼굴이래요."),
            Map.entry("펭귄상", "동그랗고 순한 눈매라 순수하고 귀여운 얼굴이래요."));

    private final AiEngineClient aiEngineClient;

    // gender: 로그인한 회원의 성별(F/M). 닮은 연예인을 같은 성별에서 찾음
    public FortuneResponse read(FaceRequest request, String gender) {
        AiFaceShape face = aiEngineClient.faceShape(request.image(), request.landmarks());
        if (!face.frontal()) {
            throw new BadRequestException(face.retake());
        }

        String shape = face.faceShape().shape();
        String[] text = SHAPES.getOrDefault(shape, SHAPES.get("달걀형"));
        return new FortuneResponse(shape, text[0], text[1], readings(face.features()),
                lookalike(request, gender), NOTICE);
    }

    // 닮은 연예인. AI 서버에 모델이나 연예인 표가 없으면 관상만 보여줌
    private FortuneResponse.Lookalike lookalike(FaceRequest request, String gender) {
        AiLookalike result;
        try {
            result = aiEngineClient.lookalike(request.image(), request.landmarks(), gender);
        } catch (AiEngineException e) {
            log.info("닮은 연예인 건너뜀: {}", e.getMessage());
            return null;
        }
        if (result == null || result.matches() == null || result.matches().isEmpty()) {
            return null;
        }
        String type = result.faceType();
        String text = type == null ? null : FACE_TYPES.getOrDefault(type, "닮은 연예인과 같은 " + type + "이래요.");
        List<FortuneResponse.Celeb> celebs = result.matches().stream()
                .map(m -> new FortuneResponse.Celeb(m.name(), m.type(), m.score()))
                .toList();
        return new FortuneResponse.Lookalike(type, text, celebs);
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
