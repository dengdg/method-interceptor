package com.zach.plugin.listener;

import com.intellij.execution.ExecutionListener;
import com.intellij.execution.process.*;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.zach.plugin.service.MyRuntimeGlobalService;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 *
 * 检查执行监听
 * @author zach_salt
 */
public class MyExecutionListener implements ExecutionListener {

    @Override
    public void processStarted(@NotNull String executorId, @NotNull ExecutionEnvironment env, @NotNull ProcessHandler handler) {
        ExecutionListener.super.processStarted(executorId, env, handler);

        if (handler instanceof KillableColoredProcessHandler killableColoredProcessHandler) {
            Process process = killableColoredProcessHandler.getProcess();
            long pid = process.pid();
            System.out.println("killableColoredProcessHandler=>Pid: " + pid);

            // 将启动的PID添加全局变量中，后面进行
            MyRuntimeGlobalService.getInstance().addPid(pid);

            // 监听进程启动完成事件
            handler.addProcessListener(new ProcessAdapter() {

                @Override
                public void startNotified(@NotNull ProcessEvent event) {
                    long pid = getPidFromProcessHandler((OSProcessHandler) handler);
                    if (pid != -1) {
                        System.out.println("killableColoredProcessHandler==>获取到目标进程PID：" + pid);
                        // // 异步加载Agent（避免阻塞IDEA主线程）
                        // new Thread(() -> {
                        //     try {
                        //         attachAgent(pid);
                        //     } catch (Exception e) {
                        //         e.printStackTrace();
                        //     }
                        // }).start();
                    }
                }
            });
        }

        System.out.println("-----------------> ");
        if (handler instanceof OSProcessHandler) {
            // 监听进程启动完成事件
            handler.addProcessListener(new ProcessAdapter() {
                @Override
                public void startNotified(@NotNull ProcessEvent event) {
                    long pid = getPidFromProcessHandler((OSProcessHandler) handler);
                    if (pid != -1) {
                        System.out.println("获取到目标进程PID：" + pid);
                        // // 异步加载Agent（避免阻塞IDEA主线程）
                        // new Thread(() -> {
                        //     try {
                        //         attachAgent(pid);
                        //     } catch (Exception e) {
                        //         e.printStackTrace();
                        //     }
                        // }).start();
                    }
                }
            });
        }
    }

    // 从ProcessHandler中提取PID
    private long getPidFromProcessHandler(OSProcessHandler processHandler) {
        // 方式1：从Java的Process对象中获取PID（推荐）
        Process process = processHandler.getProcess();
        if (process != null) {
            return getPidFromProcess(process);
        }

        // 方式2：反射获取OSProcessHandler的pid字段（兼容旧版IDEA）
        try {
            Field pidField = OSProcessHandler.class.getDeclaredField("myProcessId");
            pidField.setAccessible(true);
            Object value = pidField.get(processHandler);
            return value instanceof Number ? ((Number) value).longValue() : -1;
        } catch (NoSuchFieldException | IllegalAccessException e) {
            return -1;
        }
    }

    // 从Java Process对象中提取PID（兼容Java 8/9+）
    private long getPidFromProcess(Process process) {
        // Java 9+ 直接调用Process.pid()
        try {
            Method pidMethod = Process.class.getMethod("pid");
            return (Long) pidMethod.invoke(process);
        } catch (ReflectiveOperationException e) {
            // Java 8 反射获取实现类的pid字段（UNIXProcess/Win32Process）
            try {
                Class<?> processClass = process.getClass();
                Field pidField = processClass.getDeclaredField("pid");
                pidField.setAccessible(true);
                return pidField.getLong(process);
            } catch (ReflectiveOperationException ex) {
                ex.printStackTrace();
                return -1;
            }
        }
    }

    // 附加并加载Agent
    private void attachAgent(long pid) throws Exception {
        // 1. 附加到目标进程
        com.sun.tools.attach.VirtualMachine vm = com.sun.tools.attach.VirtualMachine.attach(String.valueOf(pid));
        try {
            // 2. 加载Agent Jar（替换为你的Agent路径）
            String agentJar = "/path/to/your/agent.jar";
            vm.loadAgent(agentJar);
            System.out.println("Agent加载成功：" + pid);

            // 3. 模拟5秒后卸载Agent
            Thread.sleep(5000);
            unloadAgent(vm, pid);
        } finally {
            // 4. 断开连接（注意：detach不代表卸载Agent）
            vm.detach();
        }
    }

    // 卸载Agent（需Agent自身支持）
    private void unloadAgent(com.sun.tools.attach.VirtualMachine vm, long pid) throws Exception {
        // 调用Agent中的自定义卸载方法（需Agent将Instrumentation保存为静态变量）
        // vm.invokeAgentMethod(
        //     "com.example.MyAgent",  // Agent类名
        //     "unload",               // 卸载方法名
        //     new Object[]{},         // 方法参数
        //     new String[]{}          // 参数类型
        // );
        System.out.println("Agent卸载成功：" + pid);
    }

    @Override
    public void processTerminated(@NotNull String executorId, @NotNull ExecutionEnvironment env, @NotNull ProcessHandler handler, int exitCode) {
        ExecutionListener.super.processTerminated(executorId, env, handler, exitCode);

        System.out.println("------------processTerminated--------->");

        // 进程结束回调函数
        if (handler instanceof KillableColoredProcessHandler killableColoredProcessHandler) {

            Process process = killableColoredProcessHandler.getProcess();

            long pid = process.pid();
            System.out.println("killableColoredProcessHandler processTerminated => Pid: " + pid);

            // 将启动的PID添加全局变量中，后面进行
            MyRuntimeGlobalService.getInstance().remove(pid);
        }

    }


// // 其他默认方法（无需实现）
    // @Override
    // public void processTerminated(@NotNull String executorId, @NotNull ExecutionResult result, int exitCode) {}
    // @Override
    // public void executionStarted(@NotNull String executorId, @NotNull RunProfile profile, @Nullable Project project) {}
}