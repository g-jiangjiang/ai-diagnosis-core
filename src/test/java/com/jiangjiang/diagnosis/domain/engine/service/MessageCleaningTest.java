package com.jiangjiang.diagnosis.domain.engine.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class MessageCleaningTest {

    @Test
    public void testMessageSplitting() {
        String rawMessage = "桑木是另外一个客户===对话记录===[用户]: 桑三 桑木\n[AI助手]: 已查询到客户「桑三」...";
        String pureMessage = rawMessage;
        if (rawMessage.contains("===对话记录===")) {
            pureMessage = rawMessage.split("===对话记录===")[0].trim();
        }

        assertEquals("桑木是另外一个客户", pureMessage);
    }

    @Test
    public void testNormalMessage() {
        String rawMessage = "你好";
        String pureMessage = rawMessage;
        if (rawMessage.contains("===对话记录===")) {
            pureMessage = rawMessage.split("===对话记录===")[0].trim();
        }

        assertEquals("你好", pureMessage);
    }
}
