package com.zach.agent.advice;

import com.zach.agent.utils.AgentUtils;
import com.zach.config.InterceptorConfig;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

import java.util.Arrays;
import java.util.List;

/**
 * Advice
 *
 * @author zach_salt
 */
public class UniversalInterceptorAdvice {

    /**
     * 规则配置信息
     */
    public static List<InterceptorConfig> configs;

    public static void setConfig(List<InterceptorConfig> configs) {
        UniversalInterceptorAdvice.configs = configs;
    }

    // region 方法执行前

    /**
     * 方法执行前
     *
     * @param className  类名
     * @param methodName 方法名
     * @param args       方法参数
     * @param method     方法
     * @return true: 执行， false：不执行
     */
    @Advice.OnMethodEnter
    public static boolean enter(
            @Advice.Origin("#t") String className,
            @Advice.Origin("#m") String methodName,
            @Advice.AllArguments Object[] args
    ) {
        System.out.println(">>> [ENTER] " + className + "." + methodName);
        System.out.println("    参数: " + Arrays.toString(args));

        // 可在此处决定是否跳过原方法（需配合 @Advice.OnMethodExit 的 @Advice.Enter）
        InterceptorConfig interceptorConfig = AgentUtils.isMatch(className, methodName, args, configs);
        if (interceptorConfig == null) {
            System.out.println(">>> [interceptorConfig] is null");
            return false;
        }

        if (!interceptorConfig.isEnabled()) {
            System.out.println(">>> [interceptorConfig] is not enabled");
            return false;
        }

        // 找到了这个拦截规则， true: 执行，false: 不执行
        return true;
    }

    // endregion

    // region 方法执行后
    @Advice.OnMethodExit
    public static void exit(@Advice.Origin("#t") String className,
                            @Advice.Origin("#m") String methodName,
                            @Advice.AllArguments Object[] args,
                            // @Advice.Origin Method method,
                            @Advice.Origin("#r") String returnType,
                            @Advice.Return(typing = Assigner.Typing.DYNAMIC, readOnly = false) Object returnValue) throws ClassNotFoundException {

        Class<?> returnTypeClass = AgentUtils.getPrimitiveType(returnType);

        boolean isVoid = returnTypeClass == void.class || returnTypeClass == Void.class;

        if (isVoid) {
            System.out.println("<<< [EXIT] " + className + "." + methodName + " (void)");
        } else {
            System.out.println("<<< [EXIT] " + className + "." + methodName + " 返回: " + returnValue);
        }

        if (isVoid) {
            return;
        }

        Object mockReturnValue = AgentUtils.getMockResult(className, methodName, args, configs, returnTypeClass);

        if (mockReturnValue != null) {
            System.out.println("修改后的返回值：" + returnValue);
            returnValue = mockReturnValue;
        }

    }
    // endregion
}
