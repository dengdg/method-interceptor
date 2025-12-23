package com.zach.agent;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zach.agent.advice.UniversalInterceptorAdvice;
import com.zach.agent.listener.ByteCodeSaveListener;
import com.zach.agent.utils.AgentUtils;
import com.zach.config.InterceptorConfig;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatchers;

import java.io.File;
import java.io.IOException;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;


/**
 * Java Agent 入口类，负责启动时增强字节码
 *
 * @author zach_salt
 */
public class InterceptorAgent {

    /**
     * 存储插件配置的拦截规则（从 IDEA 插件传递过来）
     */
    private static volatile List<InterceptorConfig> globalConfigs;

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
        // 启动UDP服务（按需开启）
        // EXECUTOR.submit(() -> startUdpServer(8888));
    }

    /**
     * JVM 运行时 attach 时调用（用于热部署增强）
     */
    public static void agentmain(String agentArgs, Instrumentation inst) throws IOException {
        System.out.println("agentArgs: " + agentArgs);

        // 1. 初始化配置
        initializeConfigs(agentArgs);
        // 2. 先注册Transformer，再触发重转换（关键：修复时机错误）
        setupAgent(inst);

        // // 3. 遍历配置触发类重转换
        // if (globalConfigs != null) {
        //     for (InterceptorConfig config : globalConfigs) {
        //         retransformLoadedClasses(config.getTargetClass());
        //     }
        // }
    }

    /**
     * 触发已加载类的重转换，应用最新的拦截规则
     * 支持指定类名匹配（通配符），批量重转换
     */
    public static void retransformLoadedClasses(String targetClass) {
        if (globalInst == null) {
            System.out.println("Instrumentation实例未初始化，无法重转换类");
            return;
        }

        // 转换为正则表达式
        String regex = targetClass.replace(".", "\\.").replace("*", ".*");
        Class<?>[] allLoadedClasses = globalInst.getAllLoadedClasses();

        for (Class<?> clazz : allLoadedClasses) {
            String className = clazz.getName();
            // 过滤条件：类名匹配 + 可修改 + 排除系统类/主类
            if (className.matches(regex)
                    && globalInst.isModifiableClass(clazz)
                    && !className.startsWith("java.")
                    && !className.startsWith("javax.")
                    && !className.equals("com.zach.TestIdeaPluginMain")) {
                try {
                    System.out.println("重转换类：" + className);
                    globalInst.retransformClasses(clazz);
                } catch (Exception e) {
                    // 捕获结构修改错误，友好跳过
                    if (e.getMessage().contains("change the schema") || e.getMessage().contains("class redefinition failed")) {
                        System.err.println("【跳过】类结构不可修改：" + className + "，原因：" + e.getMessage());
                    } else {
                        System.err.println("重转换类失败：" + className + "，原因：" + e.getMessage());
                    }
                }
            }
        }
    }

    /**
     * 配置Agent增强逻辑（核心修复）
     */
    //<editor-fold desc="实验代码">
    // private static void setupAgent(Instrumentation inst) {
    //     System.out.println("-----setupAgent---->");
    //     // 1. 保存Instrumentation实例（解决空指针问题）
    //     globalInst = inst;
    //
    //     // 2. 卸载旧的Transformer（避免重复注册）
    //     if (globalTransformer != null) {
    //         globalInst.removeTransformer(globalTransformer);
    //         globalTransformer = null;
    //         System.out.println("卸载旧的Transformer");
    //     }
    //
    //     // 3. 构建AgentBuilder
    //     AgentBuilder agentBuilder = new AgentBuilder.Default()
    //             // 忽略不可修改的类（减少错误）
    //             .ignore(
    //                     ElementMatchers.isEnum()
    //                             .or(ElementMatchers.isAnnotation())
    //                             .or(ElementMatchers.isInterface())
    //                             .or(ElementMatchers.nameStartsWith("java."))
    //                             .or(ElementMatchers.nameStartsWith("javax."))
    //                             .or(ElementMatchers.nameStartsWith("sun."))
    //             )
    //             // 添加字节码保存Listener（调试用）
    //             .with(new ByteCodeSaveListener())
    //             // 禁用类结构修改（关键：避免MethodDelegation添加字段）
    //             .disableClassFormatChanges()
    //             // 匹配所有类（后续在transform中过滤）
    //             .type(ElementMatchers.any())
    //             .transform((builder, typeDescription, classLoader, javaModule, protectionDomain) -> {
    //                 // 每次转换读取最新配置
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
    //                 // 增强方法体，禁用类格式修改
    //                 return builder.method(ElementMatchers.any())
    //                         .intercept(MethodDelegation.to(new MethodInterceptor(configs))
    //                                 .disableClassFormatChanges()); // 双重保障
    //             });
    //
    //     // 4. 生成Transformer并注册（适配ByteBuddy 1.14.x）
    //     globalTransformer = agentBuilder.installOn(inst);
    //     System.out.println("Transformer注册成功：" + (globalTransformer != null));
    // }
    //</editor-fold>

    // ======== 核心：初始化Agent（无复杂API，处理返回值） ========
    private static void setupAgent(Instrumentation inst) {

        System.out.println("-----setupAgent---->");

        globalInst = inst;

        InterceptorAdvice.setConfig(List.copyOf(globalConfigs));
        UniversalInterceptorAdvice.setConfig(List.copyOf(globalConfigs));

        // 构建AgentBuilder：极简配置，保证返回值传递
        new AgentBuilder.Default()
                // 1. 彻底排除主类（源头避免错误）
                // 2. 排除不可修改的类
                // .ignore(
                //         ElementMatchers.isEnum()
                //                 .or(ElementMatchers.isAnnotation())
                //                 .or(ElementMatchers.isInterface())
                //                 .or(ElementMatchers.nameStartsWith("java."))
                //                 .or(ElementMatchers.nameStartsWith("javax."))
                //                 .or(ElementMatchers.nameStartsWith("sun."))
                // )
                // .with(new ByteCodeSaveListener())
                .ignore(AgentUtils.ignore())
                .with(new ByteCodeSaveListener())
                // 添加自定义字节码保存Listener
                // .with(new ByteCodeSaveListener())
                // 3. 只匹配com.zach包下的业务类
                // .type(ElementMatchers.nameStartsWith("com.zach"))
                // 匹配所有
                .type(ElementMatchers.any())
                // 4. 用Advice增强，保证返回值传递
                .transform((builder, typeDescription, classLoader, javaModule, protectionDomain) -> {
                    List<InterceptorConfig> configs = globalConfigs == null ? Collections.emptyList() : globalConfigs;
                    boolean needEnhance = configs.stream()
                            .filter(InterceptorConfig::isEnabled)
                            .anyMatch(config -> matchClass(typeDescription, config.getTargetClass()));

                    System.out.println("------------needEnhance---------->: " + needEnhance);
                    if (!needEnhance) {
                        return builder;
                    }

                    // 关键：应用处理返回值的Advice
                    // return builder.visit(Advice.to(InterceptorAdvice.class).on(ElementMatchers.isMethod()
                    //         .and(ElementMatchers.named("aa"))
                    //         .and(ElementMatchers.not(ElementMatchers.returns(ElementMatchers.isPrimitive())))
                    //         .and(ElementMatchers.not(ElementMatchers.returns(void.class)))
                    //         .and(ElementMatchers.not(ElementMatchers.isHashCode())) // 排除基本类型
                    //
                    // ));
                    return builder.visit(Advice.to(UniversalInterceptorAdvice.class).on(ElementMatchers.isMethod()
                            .and(ElementMatchers.not(ElementMatchers.nameContains("$"))
                                    .and(ElementMatchers.not(ElementMatchers.isSynthetic()))))
                    );
                })
                // 直接安装到Instrumentation
                .installOn(inst);
    }

    // region 实验代码
    //
    // /**
    //  * 拦截器处理返回值的Advice类
    //  */
    // public static class InterceptorAdvice {
    //
    //     /**
    //      * Json转换器Mapper
    //      */
    //     private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    //
    //     /**
    //      * 规则配置信息
    //      */
    //     private static List<InterceptorConfig> configs;
    //
    //     public static void setConfig(List<InterceptorConfig> configs) {
    //         InterceptorAdvice.configs = configs;
    //     }
    //
    //     /**
    //      * 方法执行前：控制是否执行原方法
    //      *
    //      * @param target 实例对象
    //      * @param className 类名
    //      * @param methodName 方法名
    //      * @param args 参数
    //      * @return true： 需要代理，false: 不需执代理
    //      * @throws Exception
    //      */
    //     @Advice.OnMethodEnter(skipOn = boolean.class)
    //     public static boolean enter(
    //             // @Advice.This Object target,
    //             // 目标类名（#t 是类名简写，#m 是方法名简写）
    //             @Advice.Origin("#t") String className,
    //             @Advice.Origin("#m") String methodName,
    //             @Advice.AllArguments Object[] args
    //     ) {
    //
    //         System.out.println("【拦截】方法执行前：" );
    //         // System.out.println("【拦截】方法执行前：" + methodName + "，入参：" + (args == null ? "无" : args));
    //
    //         // // 匹配拦截规则
    //         // return configs.stream().anyMatch(config -> {
    //         //     if (!config.isEnabled()) {
    //         //         System.out.println("------------OnMethodEnter--是否启用-------->: " + false);
    //         //         return false;
    //         //     }
    //         //
    //         //     // 1. 匹配类名和方法名
    //         //     if (!matchPattern(className, config.getTargetClass()) ||
    //         //             !matchPattern(methodName, config.getTargetMethod())) {
    //         //         System.out.println("------------OnMethodEnter--匹配类名和方法名-------->: " + false);
    //         //         return false;
    //         //     }
    //         //
    //         //     // 2. 匹配参数（如果配置了参数规则）
    //         //     if (config.getParamMatchers() != null && !matchParams(args, config.getParamMatchers())) {
    //         //         System.out.println("------------OnMethodEnter---匹配参数（如果配置了参数规则）------->: " + false);
    //         //         return false;
    //         //     }
    //         //
    //         //     System.out.println("------------OnMethodEnter---------->: " + true);
    //             // 返回true执行原方法，返回false跳过原方法
    //             return true;
    //         // });
    //     }
    //
    //     // 有返回值的方法：捕获并传递返回值
    //     @Advice.OnMethodExit
    //     public static void exit(
    //             @AllArguments Object[] args,
    //             @Advice.Origin("#t") String className,
    //             @Advice.Origin("#m") String methodName,
    //             // 允许修改返回值
    //             @Advice.Return(readOnly = false) Object returnValue
    //     )  {
    //
    //
    //         System.out.println("原返回值：" + returnValue);
    //
    //         // 替换返回值
    //         // 匹配拦截规则
    //         for (InterceptorConfig config : configs) {
    //
    //             if (!config.isEnabled()) {
    //                 continue;
    //             }
    //
    //             // 1. 匹配类名和方法名
    //             if (!matchPattern(className, config.getTargetClass()) ||
    //                     !matchPattern(methodName, config.getTargetMethod())) {
    //                 continue;
    //             }
    //
    //             // 2. 匹配参数（如果配置了参数规则）
    //             if (config.getParamMatchers() != null && !matchParams(args, config.getParamMatchers())) {
    //                 continue;
    //             }
    //
    //             // 3. 匹配成功，返回 Mock 数据
    //             try {
    //                 returnValue = parseMockResult(config.getMockResult(), config.getResultType());
    //             } catch (Exception e) {
    //                 throw new RuntimeException(e);
    //             }
    //         }
    //
    //         System.out.println("修改后的返回值：" + returnValue);
    //     }
    //
    //     // void方法：重载避免空指针
    //     @Advice.OnMethodExit
    //     public static void exit(
    //             @Advice.Origin String methodName
    //     ) {
    //         System.out.println("【拦截】void方法执行后：" + methodName);
    //     }
    //
    //     /**
    //      * 通配符匹配（* 匹配任意字符）
    //      */
    //     private static boolean matchPattern(String actual, String pattern) {
    //         if (pattern == null || "*".equals(pattern)) {
    //             return true;
    //         }
    //         String regex = pattern.replace("*", ".*");
    //         return actual.matches(regex);
    //     }
    //
    //     /**
    //      * 参数匹配
    //      */
    //     private static boolean matchParams(Object[] args, List<ParamMatcher> matchers) {
    //
    //         for (ParamMatcher matcher : matchers) {
    //             int index = matcher.getParamIndex();
    //             if (index < 0 || index >= args.length) {
    //                 return false; // 参数索引越界，不匹配
    //             }
    //
    //             Object paramValue = args[index];
    //             String actualValue = paramValue == null ? "" : paramValue.toString();
    //             String matchValue = matcher.getMatchValue();
    //             MatchType matchType = matcher.getMatchType();
    //
    //             // 根据匹配类型判断
    //             boolean matched = switch (matchType) {
    //                 case EQUALS -> actualValue.equals(matchValue);
    //                 case STARTS_WITH -> actualValue.startsWith(matchValue);
    //                 case ENDS_WITH -> actualValue.endsWith(matchValue);
    //                 case CONTAINS -> actualValue.contains(matchValue);
    //             };
    //
    //             if (!matched) {
    //                 return false;
    //             }
    //         }
    //         return true;
    //     }
    //
    //     /**
    //      * 解析 Mock 返回数据（支持基本类型、字符串、JSON 对象）
    //      */
    //     private static Object parseMockResult(String mockResult, String resultType) throws Exception {
    //         if (mockResult == null || resultType == null) {
    //             return null;
    //         }
    //
    //         Class<?> type = Class.forName(resultType);
    //         // 基本类型处理
    //         if (type.isPrimitive() || type == String.class) {
    //             return parsePrimitiveOrString(mockResult, type);
    //         }
    //         // 对象类型（JSON 反序列化）
    //         return OBJECT_MAPPER.readValue(mockResult, type);
    //     }
    //
    //     private static Object parsePrimitiveOrString(String value, Class<?> type) {
    //         if (type == String.class) {
    //             return value;
    //         } else if (type == int.class || type == Integer.class) {
    //             return Integer.parseInt(value);
    //         } else if (type == long.class || type == Long.class) {
    //             return Long.parseLong(value);
    //         } else if (type == boolean.class || type == Boolean.class) {
    //             return Boolean.parseBoolean(value);
    //         } else if (type == double.class || type == Double.class) {
    //             return Double.parseDouble(value);
    //         }
    //         return value;
    //     }
    // }
    // endregion

    // region 保持字节码监听器
    //
    // /**
    //  * 自定义Listener：保存增强后的字节码（调试用）
    //  */
    // public static class ByteCodeSaveListener implements AgentBuilder.Listener {
    //     private static final String OUTPUT_DIR = "bytebuddy-bytecode/";
    //
    //     public ByteCodeSaveListener() {
    //         new File(OUTPUT_DIR).mkdirs();
    //     }
    //
    //     @Override
    //     public void onDiscovery(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
    //     }
    //
    //     @Override
    //     public void onTransformation(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded, DynamicType dynamicType) {
    //         try {
    //             byte[] byteCode = dynamicType.getBytes();
    //             String className = typeDescription.getName();
    //             String classFilePath = OUTPUT_DIR + className.replace('.', '/') + ".class";
    //             File outputFile = new File(classFilePath);
    //
    //             outputFile.getParentFile().mkdirs();
    //             try (FileOutputStream fos = new FileOutputStream(outputFile)) {
    //                 fos.write(byteCode);
    //             }
    //             // System.out.println("已保存字节码：" + outputFile.getAbsolutePath());
    //         } catch (IOException e) {
    //             System.err.println("保存字节码失败：" + typeDescription.getName());
    //         }
    //     }
    //
    //     @Override
    //     public void onIgnored(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded) {
    //     }
    //
    //     @Override
    //     public void onError(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded, Throwable throwable) {
    //         System.err.println("增强错误：" + typeName + "，原因：" + throwable.getMessage());
    //         throwable.printStackTrace();
    //     }
    //
    //     @Override
    //     public void onComplete(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
    //     }
    // }
    // endregion

    /**
     * 类名匹配（支持通配符 *）
     */
    private static boolean matchClass(TypeDescription typeDesc, String targetClass) {
        String className = typeDesc.getName();
        String regex = targetClass.replace(".", "\\.").replace("*", ".*");
        return className.matches(regex);
    }

    /**
     * 读取配置文件初始化拦截规则
     */
    private static void initializeConfigs(String agentArgs) throws IOException {
        if (agentArgs == null || agentArgs.isEmpty()) {
            System.out.println("agentArgs is empty");
            return;
        }

        File file = new File(agentArgs);
        if (!file.exists()) {
            System.out.println("配置文件不存在：" + agentArgs);
            return;
        }

        ObjectMapper mapper = new ObjectMapper();
        byte[] bytes = Files.readAllBytes(file.toPath());
        globalConfigs = mapper.readValue(bytes,
                mapper.getTypeFactory().constructCollectionType(List.class, InterceptorConfig.class));
        System.out.println("配置加载成功：" + JSONUtil.toJsonStr(globalConfigs));
    }

    // 供 IDEA 插件设置拦截规则
    public static void setGlobalConfigs(List<InterceptorConfig> configs) {
        globalConfigs = configs;
    }
}