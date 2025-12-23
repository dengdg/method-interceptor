package com.zach.plugin.service;


import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author zach_salt
 */
@Service(value = Service.Level.APP)
public final class MyRuntimeGlobalService {

    private static final ConcurrentHashMap<Object, Object> GLOBAL_DATA = new ConcurrentHashMap<>();


    public static final String PID_KEY = "PID_KEY";

    /**
     * 获取单例实例
     *
     * @return 获取Service
     */
    public static MyRuntimeGlobalService getInstance() {
        return ApplicationManager.getApplication().getService(MyRuntimeGlobalService.class);
    }

    /**
     * 添加PID
     *
     * @param pid PID
     */
    public void addPid(Long pid) {
        getPid().add(pid);
    }

    /**
     * 获取所有的PID
     *
     * @return 所有的PID
     */
    public List<Long> getPid() {
        List<Long> list = (List<Long>) GLOBAL_DATA.getOrDefault(PID_KEY, new ArrayList<Long>());
        GLOBAL_DATA.put(PID_KEY, list);
        return list;
    }

    /**
     * 删除PID
     *
     * @param pid 存储的PID
     */
    public void remove(Long pid) {
        getPid().remove(pid);
    }
}
