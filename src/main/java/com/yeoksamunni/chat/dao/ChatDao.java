package com.yeoksamunni.chat.dao;

import com.yeoksamunni.chat.dto.ChatMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChatDao {

    int insert(ChatMessage message);

    // 오래된 것부터
    List<ChatMessage> selectByReport(Long reportId);

    ChatMessage selectByRequestKey(@Param("reportId") Long reportId, @Param("key") String key);
}
