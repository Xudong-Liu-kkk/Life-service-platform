package com.example.canal;

import com.alibaba.otter.canal.protocol.CanalEntry;

/**
 * 把 Canal binlog 事件转换成业务消息的中间层。
 */
public interface CanalBinlogRelay {

    void process(CanalEntry.Entry entry);
}
