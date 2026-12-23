package com.yeoksamunni.gmskey;

// enabled: 이 서버에서 내 키를 쓸 수 있는지. masked: 앞 4자리와 뒤 4자리만 (넣지 않았으면 null)
public record GmsKeyResponse(boolean enabled, String masked) {

    static GmsKeyResponse of(boolean enabled, String key) {
        return new GmsKeyResponse(enabled, key == null ? null : key.substring(0, 4) + "••••" + key.substring(key.length() - 4));
    }
}
