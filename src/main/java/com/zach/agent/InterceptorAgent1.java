package com.zach.agent;

import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zach.config.InterceptorConfig;
import com.zach.core.MethodInterceptor;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.DynamicType;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.matcher.ElementMatchers;
import net.bytebuddy.utility.JavaModule;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.ProtectionDomain;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;


/**
 * Java Agent 入口类，负责启动时增强字节码
 *
 * @author zach_salt
 */
public class InterceptorAgent1 {

    private static ExecutorService EXECUTOR = ThreadUtil.newFixedExecutor(10, "Agent-Udp", true);

    // 存储插件配置的拦截规则（从 IDEA 插件传递过来）
    private static List<InterceptorConfig> globalConfigs;



    /**
     * 保存注册的Transformer，用于卸载旧的
     */
    private static ClassFileTransformer globalTransformer;


    /**
     * 保存Instrumentation实例
     */
    private static Instrumentation globalInst;


    /**
     * JVM 启动时调用（通过 -javaagent 参数）
     */
    public static void premain(String agentArgs, Instrumentation inst) throws IOException {
        initializeConfigs(agentArgs);
        setupAgent(inst);
    }

    /**
     * JVM 运行时 attach 时调用（用于热部署增强）
     */
    public static void agentmain(String agentArgs, Instrumentation inst) throws IOException {

        System.out.println("agentArgs: " + agentArgs);

        initializeConfigs(agentArgs);

        for (InterceptorConfig globalConfig : globalConfigs) {
            retransformLoadedClasses(globalConfig.getTargetClass()); // 触发com包下的类重转换，此时transform会执行
        }

        setupAgent(inst);

        // try (WatchService watchService = FileSystems.getDefault().newWatchService()) {
        //     // 2. 注册要监控的目录（这里监控当前目录）
        //     Path monitoredDir = Paths.get(".");
        //     monitoredDir.register(
        //             watchService,
        //             StandardWatchEventKinds.ENTRY_CREATE,
        //             StandardWatchEventKinds.ENTRY_DELETE,
        //             StandardWatchEventKinds.ENTRY_MODIFY
        //     );
        //
        //     System.out.println("开始监控目录：" + monitoredDir);
        // }
    }


    // ========== 关键：确保该方法完整定义且为public static ==========
    /**
     * 触发已加载类的重转换，应用最新的拦截规则
     * 支持指定类名前缀，批量重转换
     * @param classNamePrefix 类名前缀（如"com"，表示重转换com包下的所有类）
     */
    public static void retransformLoadedClasses(String classNamePrefix) { // 改为public
        if (globalInst == null) {
            System.out.println("Instrumentation实例未初始化，无法重转换类");
            return;
        }

        // 获取JVM中已加载的所有类
        Class<?>[] allLoadedClasses = globalInst.getAllLoadedClasses();
        for (Class<?> clazz : allLoadedClasses) {
            // 过滤出目标类（根据配置的类名前缀/通配符）
            if (clazz.getName().startsWith(classNamePrefix) && globalInst.isModifiableClass(clazz)) {
                try {
                    System.out.println("重转换类：" + clazz.getName());
                    globalInst.retransformClasses(clazz); // 触发类的重转换
                } catch (Exception e) {
                    System.err.println("重转换类失败：" + clazz.getName() + "，原因：" + e.getMessage());
                }
            }
        }
    }

    public static void startUdpServer(int agentArgs) {
        // 用 Hutool 创建固定大小的线程池（10 个线程）
        // private static final ExecutorService executor = ExecutorU

        int port = 8888;
        try (DatagramSocket serverSocket = new DatagramSocket(port)) {
            System.out.println("多线程 UDP Server 启动成功，监听端口：" + port);
            byte[] buffer = new byte[1024];

            while (true) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

                serverSocket.receive(packet);

                // 提交任务到线程池，异步处理
                EXECUTOR.submit(() -> handleClientData(serverSocket, packet));

                // 重置数据包长度
                packet.setLength(buffer.length);


                // 重置数据包长度
                packet.setLength(buffer.length);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 处理客户端数据
     */
    private static void handleClientData(DatagramSocket serverSocket, DatagramPacket packet) {
        try {
            String receiveData = new String(
                    packet.getData(),
                    0,
                    packet.getLength(),
                    StandardCharsets.UTF_8
            );
            System.out.printf(
                    "线程[%s]接收到客户端[%s:%d]的数据：%s%n",
                    Thread.currentThread().getName(),
                    packet.getAddress(),
                    packet.getPort(),
                    receiveData
            );

            // 发送响应
            String responseData = "多线程服务器已收到：" + receiveData;
            // byte[] responseBytes = responseData.getBytes(CharsetUtil.UTF_8);
            byte[] responseBytes = responseData.getBytes(StandardCharsets.UTF_8);
            DatagramPacket responsePacket = new DatagramPacket(
                    responseBytes,
                    responseBytes.length,
                    packet.getAddress(),
                    packet.getPort()
            );
            serverSocket.send(responsePacket);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void close() {
        // 注册 JVM 关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            // 优雅关闭线程池
            EXECUTOR.shutdown();
        }));
    }

    // private static void setupAgent(Instrumentation inst) {
    //
    //     System.out.println("-----setupAgent---->");
    //
    //
    //     // 初始化 ByteBuddy Agent
    //     new AgentBuilder.Default()
    //             // 只增强配置中的目标类
    //             .type(ElementMatchers.any())
    //             .transform((builder, typeDescription, classLoader, javaModule, parentClassLoader) -> {
    //                 // 检查当前类是否在拦截规则中
    //                 List<InterceptorConfig> configs = globalConfigs == null ? Collections.emptyList() : globalConfigs;
    //                 boolean needEnhance = configs.stream()
    //                         .filter(InterceptorConfig::isEnabled)
    //                         .anyMatch(config -> matchClass(typeDescription, config.getTargetClass()));
    //
    //                 System.out.println("------------needEnhance---------->: " + needEnhance);
    //                 if (!needEnhance) {
    //                     return builder;
    //                 }
    //
    //                 // 对目标方法进行增强
    //                 return builder.method(ElementMatchers.any())
    //                         .intercept(MethodDelegation.to(new MethodInterceptor(configs)));
    //             })
    //             .installOn(inst);
    // }

    // private static void setupAgent(Instrumentation inst) {
    //     System.out.println("-----setupAgent---->");
    //     // 保存Instrumentation实例
    //     globalInst = inst;
    //
    //     // 先卸载旧的Transformer（避免重复注册）
    //     if (globalTransformer != null) {
    //         inst.removeTransformer(globalTransformer);
    //     }
    //
    //     // 构建单例Transformer，每次转换都读取最新的globalConfigs
    //     globalTransformer = new AgentBuilder.Default()
    //             .type(ElementMatchers.any())
    //             .transform((builder, typeDescription, classLoader, javaModule, parentClassLoader) -> {
    //                 // 每次转换时都读取最新的globalConfigs（核心：不再用局部变量快照）
    //                 List<InterceptorConfig> configs = globalConfigs == null ? Collections.emptyList() : globalConfigs;
    //                 boolean needEnhance = configs.stream()
    //                         .filter(InterceptorConfig::isEnabled)
    //                         .anyMatch(config -> matchClass(typeDescription, config.getTargetClass()));
    //
    //                 System.out.println("------------needEnhance---------->: " + needEnhance);
    //                 if (!needEnhance) {
    //                     return builder;
    //                 }
    //
    //                 // 对目标方法进行增强，传递最新的configs
    //                 return builder.method(ElementMatchers.any())
    //                         .intercept(MethodDelegation.to(new MethodInterceptor(configs)));
    //             })
    //             .make() // 生成Transformer
    //             .transformer(); // 提取ClassFileTransformer
    //
    //     // 注册Transformer到Instrumentation
    //     inst.addTransformer(globalTransformer, true); // 第二个参数为true：支持重转换
    // }
    //
    private static void setupAgent(Instrumentation inst) {

        System.out.println("-----setupAgent---->");

        // 1. 先卸载旧的Transformer（避免重复注册）
        if (globalTransformer != null) {
            globalInst.removeTransformer(globalTransformer);
            System.out.println("先卸载旧的Transformer（避免重复注册）");
            globalTransformer = null;
        }


        // 2. 构建AgentBuilder，并配置增强逻辑
        AgentBuilder agentBuilder = new AgentBuilder.Default()
                .ignore(
                        ElementMatchers.isEnum()
                                .or(ElementMatchers.isAnnotation())
                                .or(ElementMatchers.isInterface())
                                .or(ElementMatchers.nameStartsWith("java."))
                                .or(ElementMatchers.nameStartsWith("javax."))
                                .or(ElementMatchers.nameStartsWith("sun."))
                )
                // 添加自定义字节码保存Listener
                .with(new ByteCodeSaveListener())
                // .disableClassFormatChanges()
                // 2. 使用REBASE模式（保留原有方法结构，仅重写方法体）
                .with(AgentBuilder.RedefinitionStrategy.DISABLED)
                // .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                // 匹配所有类（后续在transform中过滤）
                .type(ElementMatchers.any())
                .transform((builder, typeDescription, classLoader, javaModule, protectionDomain) -> {
                    // 每次转换时读取最新的globalConfigs（核心：保证配置实时性）
                    List<InterceptorConfig> configs = globalConfigs == null ? Collections.emptyList() : globalConfigs;
                    boolean needEnhance = configs.stream()
                            .filter(InterceptorConfig::isEnabled)
                            .anyMatch(config -> matchClass(typeDescription, config.getTargetClass()));

                    System.out.println("------------needEnhance---------->: " + needEnhance);
                    if (!needEnhance) {
                        return builder;
                    }

                    // 对目标方法增强，传递最新配置
                        return builder.method(ElementMatchers.any())
                                .intercept(MethodDelegation.to(new MethodInterceptor(configs)));
                });

        // 3. 生成ClassFileTransformer（关键：替代原来的.make()）
        globalTransformer = agentBuilder.makeRaw(); // ByteBuddy 1.10+ 支持的方法


        System.out.println("globalTransformer==null: " + (globalTransformer == null));

        // 4. 注册Transformer到Instrumentation
        inst.addTransformer(globalTransformer, true); // 第二个参数true：支持重转换

        globalInst = inst; // 保存Instrumentation实例
    }

    // 自定义Listener，捕获增强后的字节码
    public static class ByteCodeSaveListener implements AgentBuilder.Listener {
        // 字节码输出目录
        private static final String OUTPUT_DIR = "bytebuddy-bytecode/";

        public ByteCodeSaveListener() {
            // 创建输出目录
            new File(OUTPUT_DIR).mkdirs();
        }

        @Override
        public void onDiscovery(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {

        }

        @Override
        public void onTransformation(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded, DynamicType dynamicType) {
            // 捕获增强后的字节码
            byte[] byteCode = dynamicType.getBytes();
            String className = typeDescription.getName();
            // 将类名的点替换为斜杠，生成文件路径（如 com/zach/Test.class）
            String classFilePath = className.replace('.', '/') + ".class";
            File outputFile = new File(OUTPUT_DIR + classFilePath);

            try {
                // 创建父目录
                outputFile.getParentFile().mkdirs();
                // 写入字节码到文件
                try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                    fos.write(byteCode);
                }
                System.out.println("已保存增强后的字节码：" + outputFile.getAbsolutePath());
            } catch (IOException e) {
                System.err.println("保存字节码失败：" + className);
            }
        }

        // 其他方法默认实现
        @Override
        public void onIgnored(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded) {}
        @Override
        public void onError(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded, Throwable throwable) {}
        @Override
        public void onComplete(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {}
    }

    // 自定义 ClassFileTransformer 捕获字节码
    public static class ByteCodeCaptureTransformer implements ClassFileTransformer {
        @Override
        public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                ProtectionDomain protectionDomain, byte[] classfileBuffer) {
            // className 是类的内部名（如 com/zach/Test）
            if (className != null && className.startsWith("com/zach")) {
                // 保存原始/增强后的字节码
                saveByteCode(className, classfileBuffer);
                // 如果你在这个方法中修改了字节码，返回修改后的字节码即可
            }
            return classfileBuffer;
        }

        private void saveByteCode(String className, byte[] byteCode) {
            String outputPath = "bytebuddy-bytecode/" + className + ".class";
            File file = new File(outputPath);
            file.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(byteCode);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    // private static void setupAgent(Instrumentation inst) {
    //     System.out.println("-----setupAgent---->");
    //     globalInst = inst;
    //
    //     // 先卸载旧的Transformer
    //     if (globalTransformer != null) {
    //         inst.removeTransformer(globalTransformer);
    //         globalTransformer = null;
    //     }
    //
    //     // 构建AgentBuilder，添加关键配置避免类结构修改
    //     AgentBuilder agentBuilder = new AgentBuilder.Default()
    //             // 1. 跳过不可修改的类（系统类、枚举、注解等）
    //             .ignore(
    //                     ElementMatchers.isEnum()
    //                             .or(ElementMatchers.isAnnotation())
    //                             .or(ElementMatchers.isInterface())
    //                             .or(ElementMatchers.nameStartsWith("java."))
    //                             .or(ElementMatchers.nameStartsWith("javax."))
    //                             .or(ElementMatchers.nameStartsWith("sun."))
    //             )
    //             // 2. 使用REBASE模式（保留原有方法结构，仅重写方法体）
    //             .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
    //             // 3. 忽略类结构修改的错误（可选）
    //             // .with(AgentBuilder.Listener.WithErrorsOnly)
    //             // 4. 匹配目标类（避免全局匹配，减少不必要的增强）
    //             .type(ElementMatchers.any())
    //             .transform((builder, typeDescription, classLoader, javaModule, protectionDomain) -> {
    //                 List<InterceptorConfig> configs = globalConfigs == null ? Collections.emptyList() : globalConfigs;
    //                 boolean needEnhance = configs.stream()
    //                         .filter(InterceptorConfig::isEnabled)
    //                         .anyMatch(config -> matchClass(typeDescription, config.getTargetClass()));
    //
    //                 System.out.println("------------needEnhance---------->: " + needEnhance);
    //                 if (!needEnhance) {
    //                     return builder;
    //                 }
    //
    //                 // 5. 仅增强方法体，不修改类结构
    //                 return builder.method(ElementMatchers.any())
    //                         .intercept(MethodDelegation.to(new MethodInterceptor(configs))
    //                         );
    //             })
    //             // 关键：禁用ByteBuddy的自动字段添加（如避免为@FieldValue添加字段）
    //             .disableClassFormatChanges();
    //
    //     // 生成Transformer并注册
    //     globalTransformer = agentBuilder.makeRaw();
    //     inst.addTransformer(globalTransformer, true);
    // }

    /**
     * 类名匹配（支持通配符 *）
     */
    // private static boolean matchClass(TypeDescription typeDesc, String targetClass) {
    //     String className = typeDesc.getName();
    //     System.out.println("targetClass： " + targetClass);
    //     System.out.println("className:" + className);
    //     System.out.println("matchClass:" + targetClass.replace("*", ".*").matches(className));
    //     return targetClass.replace("*", ".*").matches(className);
    // }
    private static boolean matchClass(TypeDescription typeDesc, String targetClass) {
        String className = typeDesc.getName();
        // 将通配符转换为正则表达式（* 匹配任意字符，** 可匹配多级包名，可选扩展）
        String regex = targetClass.replace(".", "\\.").replace("*", ".*");
        System.out.println("targetClass： " + targetClass);
        System.out.println("className:" + className);
        System.out.println("regex:" + regex);
        System.out.println("matchClass:" + className.matches(regex));
        // 正确逻辑：目标类名匹配正则表达式
        return className.matches(regex);
    }

    // 供 IDEA 插件设置拦截规则
    public static void setGlobalConfigs(List<InterceptorConfig> configs) {
        globalConfigs = configs;
    }

    /**
     * 读取 agentArgs 指定的 JSON 配置文件，初始化拦截规则
     * agentArgs 传入文件绝对路径
     */
    private static void initializeConfigs(String agentArgs) throws IOException {
        try {
            if (agentArgs == null || agentArgs.isEmpty()) {
                System.out.println("agentArgs is empy");
                return;
            }
            File file = new File(agentArgs);
            if (!file.exists()) {
                System.out.println("agentArgs  file not exists");
                return;
            }
            ObjectMapper mapper = new ObjectMapper();
            byte[] bytes = Files.readAllBytes(file.toPath());
            List<InterceptorConfig> configs = mapper.readValue(bytes,
                    mapper.getTypeFactory().constructCollectionType(List.class, InterceptorConfig.class));
            globalConfigs = configs;
            System.out.println("globalConfigs: " + JSONUtil.toJsonStr(globalConfigs));
        } catch (Exception e) {
            // 静默失败，保持不拦
            System.err.println(e.getMessage());
            throw e;
        }
    }
}
