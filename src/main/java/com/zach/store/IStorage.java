package com.zach.store;

import java.io.File;

/**
 * 存储策略
 * @author zach_salt
 */
public interface IStorage<T> {

    /**
     * 保存配置
     *
     * @param t
     */
    void save(T t, File file);

    /**
     * 加载配置
     *
     * @return T
     */
    T load(File file);
}
