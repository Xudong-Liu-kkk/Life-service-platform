package com.example;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.example.common.Result;
import com.example.controller.SeckillController;
import com.example.vo.SeckillResultVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeckillSentinelControllerTest {

    @Test
    @DisplayName("秒杀入口被 Sentinel 限流时返回友好的抢购提示")
    void grabBlockHandlerReturnsBusyResult() {
        Result<SeckillResultVO> result = SeckillController.handleGrabBlocked(1001L, new FakeBlockException());

        assertEquals(429, result.getCode());
        assertEquals("当前抢购人数过多，请稍后再试", result.getMessage());
    }

    private static class FakeBlockException extends BlockException {
        FakeBlockException() {
            super("blocked");
        }
    }
}
