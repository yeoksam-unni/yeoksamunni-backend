package com.yeoksamunni.gmskey;

// 형식 검사를 @Valid로 하지 않음: 검증 오류에는 입력한 값이 그대로 들어가서 로그에 남을 수 있음
public record GmsKeyRequest(String key) {

    @Override
    public String toString() {
        return "GmsKeyRequest[key=***]";
    }
}
