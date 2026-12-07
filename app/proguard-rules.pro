# 墨音：目前没有反射/序列化，保留默认规则即可。
# 如后续加入 WebView/JS 桥、反射解析 JSON 等，在这里补 -keep。

# security-crypto 依赖的 tink 引用了 errorprone 注解（编译期注解，运行时不需要）
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
