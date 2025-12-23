package com.zach.agent.listener;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.DynamicType;
import net.bytebuddy.utility.JavaModule;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * 自定义Listener：保存增强后的字节码（调试用）
 *
 * @author zach_salt
 */
public class ByteCodeSaveListener implements AgentBuilder.Listener {

    private static final String OUTPUT_DIR = "bytebuddy-bytecode/";

    public ByteCodeSaveListener() {
        boolean mkdirs = new File(OUTPUT_DIR).mkdirs();
    }

    public ByteCodeSaveListener(String outputDir) {
        new File(outputDir).mkdirs();
    }

    @Override
    public void onDiscovery(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
    }

    @Override
    public void onTransformation(TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded, DynamicType dynamicType) {
        try {
            byte[] byteCode = dynamicType.getBytes();
            String className = typeDescription.getName();
            String classFilePath = OUTPUT_DIR + className.replace('.', '/') + ".class";
            File outputFile = new File(classFilePath);

            outputFile.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                fos.write(byteCode);
            }
            // System.out.println("已保存字节码：" + outputFile.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("保存字节码失败：" + typeDescription.getName());
        }
    }

    @Override
    public void onIgnored(@NotNull TypeDescription typeDescription, ClassLoader classLoader, JavaModule module, boolean loaded) {
    }

    @Override
    public void onError(@NotNull String typeName, ClassLoader classLoader, JavaModule module, boolean loaded, Throwable throwable) {
        System.err.println("增强错误：" + typeName + "，原因：" + throwable.getMessage());
        throwable.printStackTrace();
    }

    @Override
    public void onComplete(String typeName, ClassLoader classLoader, JavaModule module, boolean loaded) {
    }
}