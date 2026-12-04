package com.novel.book.app.engine.speech

import android.content.Context
import java.io.File
import java.io.Serializable
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

internal data class DexProfile(
    val label: String,
    val engineEnum: String,
    val genderEnum: String,
    val metadataClass: String,
    val pathFactoryClass: String,
    val pathFactoryMethod: String = "h",
    val engineFactoryClass: String,
    val engineFactoryMethod: String,
    val emptyContextClass: String,
    val emptyContextField: String = "a",
    val suspendedClass: String,
    val suspendedField: String = "a",
    val baseContinuation: String,
    val contextHolders: List<Pair<String, String>>,
    val failureClass: String,
    val failureField: String = "a",
)

internal object NovelBookDexProfileResolver {
    private val KNOWN_ENGINE_NAMES = setOf("PIPER", "VIFAST", "VIENEU", "VIENEU_NANO", "SUPERTONIC", "KORVA")
    private val REQUIRED_GENDER_NAMES = setOf("MALE", "FEMALE", "MULTI")

    private val PROFILE_VBOOK_127 = DexProfile(
        label = "vBook 1.2.7",
        engineEnum = "ap",
        genderEnum = "em",
        metadataClass = "km",
        pathFactoryClass = "dv0",
        pathFactoryMethod = "h",
        engineFactoryClass = "use",
        engineFactoryMethod = "h",
        emptyContextClass = "g36",
        emptyContextField = "a",
        suspendedClass = "oz3",
        suspendedField = "a",
        baseContinuation = "Lev3;",
        contextHolders = listOf("q21" to "m"),
        failureClass = "wre",
        failureField = "a",
    )

    private val PROFILE_VBOOK_132 = DexProfile(
        label = "vBook 1.3.2",
        engineEnum = "cp",
        genderEnum = "fm",
        metadataClass = "lm",
        pathFactoryClass = "gv0",
        pathFactoryMethod = "h",
        engineFactoryClass = "amd",
        engineFactoryMethod = "z",
        emptyContextClass = "o46",
        emptyContextField = "a",
        suspendedClass = "qz3",
        suspendedField = "a",
        baseContinuation = "Lhv3;",
        contextHolders = listOf("qh1" to "p", "qcm" to "e"),
        failureClass = "oue",
        failureField = "a",
    )

    fun resolve(loader: ClassLoader, dexArchives: List<File>): DexProfile {
        if (isProfileCompatible(loader, PROFILE_VBOOK_127)) return PROFILE_VBOOK_127
        if (isProfileCompatible(loader, PROFILE_VBOOK_132)) return PROFILE_VBOOK_132
        return discoverProfile(loader, dexArchives)
    }

    fun injectAppContext(loader: ClassLoader, profile: DexProfile, appContext: Context) {
        val targets = LinkedHashSet<Pair<String, String>>().apply {
            addAll(profile.contextHolders)
            add("org.jetbrains.compose.resources.AndroidContextProvider" to "a")
        }
        for ((className, fieldName) in targets) {
            runCatching {
                val field = loader.loadClass(className).getDeclaredField(fieldName)
                if (Modifier.isStatic(field.modifiers) &&
                    field.type.isAssignableFrom(appContext.javaClass)
                ) {
                    field.isAccessible = true
                    if (field.get(null) == null) {
                        field.set(null, appContext)
                    }
                }
            }
        }
    }

    fun invokePathFactory(loader: ClassLoader, profile: DexProfile, path: String, normalize: Boolean): Any {
        val factoryClass = loader.loadClass(profile.pathFactoryClass)
        val method = findMethod(
            factoryClass,
            profile.pathFactoryMethod,
            String::class.java,
            Boolean::class.javaPrimitiveType!!,
        )
        method.isAccessible = true
        val receiver = if (Modifier.isStatic(method.modifiers)) null else findSingletonInstance(factoryClass, loader)
        return checkNotNull(method.invoke(receiver, path, normalize)) {
            "Không tạo được đường dẫn model từ ${profile.pathFactoryClass}.${profile.pathFactoryMethod}"
        }
    }

    fun resolveEmptyCoroutineContext(loader: ClassLoader, profile: DexProfile): Any {
        val cls = loader.loadClass(profile.emptyContextClass)
        val field = cls.getDeclaredField(profile.emptyContextField).apply { isAccessible = true }
        return checkNotNull(field.get(null)) {
            "Không đọc được EmptyCoroutineContext từ ${profile.emptyContextClass}.${profile.emptyContextField}"
        }
    }

    fun resolveCoroutineSuspended(loader: ClassLoader, profile: DexProfile): Any {
        val cls = loader.loadClass(profile.suspendedClass)
        cls.enumConstants?.firstOrNull { (it as? Enum<*>)?.name == "COROUTINE_SUSPENDED" }?.let { return it }
        val field = cls.getDeclaredField(profile.suspendedField).apply { isAccessible = true }
        return checkNotNull(field.get(null)) {
            "Không đọc được COROUTINE_SUSPENDED từ ${profile.suspendedClass}.${profile.suspendedField}"
        }
    }

    fun findLoadMethod(
        engineClass: Class<*>,
        metadataClass: Class<*>,
        pathClass: Class<*>,
        continuationClass: Class<*>,
    ): Method? {
        val candidates = engineClass.methods.filter { m ->
            val p = m.parameterTypes
            p.size == 3 &&
                p[0].isAssignableFrom(metadataClass) &&
                p[1].isAssignableFrom(pathClass) &&
                p[2] == continuationClass
        }
        return candidates.firstOrNull { it.name == "c" }
            ?: candidates.firstOrNull()
            ?: engineClass.methods.firstOrNull { it.name == "c" && it.parameterTypes.size == 3 }
    }

    fun findSynthesizeMethod(engineClass: Class<*>, continuationClass: Class<*>): Method? {
        val candidates = engineClass.methods.filter { m ->
            val p = m.parameterTypes
            p.size == 7 &&
                p[0] == String::class.java &&
                p[1] == Int::class.javaPrimitiveType &&
                p[2] == Double::class.javaPrimitiveType &&
                p[3] == Boolean::class.javaPrimitiveType &&
                p[4] == Boolean::class.javaPrimitiveType &&
                p[5] == String::class.java &&
                p[6] == continuationClass
        }
        return candidates.firstOrNull { it.name == "d" }
            ?: candidates.firstOrNull()
            ?: engineClass.methods.firstOrNull { it.name == "d" && it.parameterTypes.size == 7 }
    }

    fun findSampleRateMethod(engineClass: Class<*>): Method? {
        val candidates = engineClass.methods.filter { m ->
            m.parameterTypes.isEmpty() &&
                m.declaringClass != Any::class.java &&
                (m.returnType == Int::class.javaPrimitiveType || m.returnType == Int::class.javaObjectType) &&
                m.name != "hashCode"
        }
        return candidates.firstOrNull { it.name == "e" } ?: candidates.firstOrNull()
    }

    fun findReleaseMethod(engineClass: Class<*>): Method? {
        val candidates = engineClass.methods.filter { m ->
            m.parameterTypes.isEmpty() &&
                m.declaringClass != Any::class.java &&
                m.returnType == Void.TYPE &&
                !Modifier.isStatic(m.modifiers)
        }
        return candidates.firstOrNull { it.name == "a" } ?: candidates.firstOrNull()
    }

    private fun isProfileCompatible(loader: ClassLoader, profile: DexProfile): Boolean = runCatching {
        val engineEnum = loader.loadClass(profile.engineEnum)
        if (!isEngineEnumClass(engineEnum)) return false
        val genderEnum = loader.loadClass(profile.genderEnum)
        if (!isGenderEnumClass(genderEnum)) return false
        val metadata = loader.loadClass(profile.metadataClass)
        metadata.getConstructor(
            String::class.java,
            String::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Map::class.java,
            genderEnum,
            Long::class.javaPrimitiveType,
            engineEnum,
            String::class.java,
            List::class.java,
        )
        val pathFactory = loader.loadClass(profile.pathFactoryClass)
        findMethod(pathFactory, profile.pathFactoryMethod, String::class.java, Boolean::class.javaPrimitiveType!!)
        val engineFactory = loader.loadClass(profile.engineFactoryClass)
        findMethod(engineFactory, profile.engineFactoryMethod, engineEnum)
        val emptyContext = loader.loadClass(profile.emptyContextClass)
        emptyContext.getDeclaredField(profile.emptyContextField)
        val suspended = loader.loadClass(profile.suspendedClass)
        suspended.getDeclaredField(profile.suspendedField)
        val continuation = loader.loadClass("kotlin.coroutines.Continuation")
        val baseCont = loader.loadClass(descriptorToClassName(profile.baseContinuation))
        if (!Modifier.isAbstract(baseCont.modifiers) || !continuation.isAssignableFrom(baseCont)) return false
        baseCont.getDeclaredConstructor(continuation)
        val firstHolder = profile.contextHolders.firstOrNull() ?: return false
        val ctxField = loader.loadClass(firstHolder.first).getDeclaredField(firstHolder.second)
        if (!Modifier.isStatic(ctxField.modifiers) || !Context::class.java.isAssignableFrom(ctxField.type)) return false
        true
    }.getOrDefault(false)

    private fun discoverProfile(loader: ClassLoader, dexArchives: List<File>): DexProfile {
        val index = scanDexArchives(dexArchives)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")

        // 1. Engine enum (contains PIPER, VIFAST, VIENEU, SUPERTONIC, KORVA...)
        val enumClassNames = index.classDefs
            .asSequence()
            .filter { it.superDesc == "Ljava/lang/Enum;" }
            .map { descriptorToClassName(it.classDesc) }
            .sortedBy { if ('.' in it) 1 else 0 }
            .toList()

        val engineEnumClass = enumClassNames.firstNotNullOfOrNull { name ->
            runCatching { loader.loadClass(name) }.getOrNull()?.takeIf(::isEngineEnumClass)
        } ?: error("Không tìm thấy enum bộ máy giọng đọc trong runtime tích hợp")
        val engineEnumDesc = classNameToDescriptor(engineEnumClass.name)

        // 2. Metadata class & gender enum via 11-arg constructor signature
        var metadataClassName: String? = null
        var genderEnumClassName: String? = null
        for (method in index.methods) {
            if (method.name != "<init>" || method.classDesc !in index.definedClasses) continue
            val p = method.paramDescs
            if (p.size == 11 &&
                p[0] == "Ljava/lang/String;" &&
                p[1] == "Ljava/lang/String;" &&
                p[2] == "Ljava/lang/String;" &&
                p[3] == "I" &&
                p[4] == "I" &&
                p[5] == "Ljava/util/Map;" &&
                p[7] == "J" &&
                p[8] == engineEnumDesc &&
                p[9] == "Ljava/lang/String;" &&
                p[10] == "Ljava/util/List;"
            ) {
                val candidateGenderName = descriptorToClassName(p[6])
                val candidateGender = runCatching { loader.loadClass(candidateGenderName) }.getOrNull()
                if (candidateGender != null && isGenderEnumClass(candidateGender)) {
                    metadataClassName = descriptorToClassName(method.classDesc)
                    genderEnumClassName = candidateGender.name
                    break
                }
            }
        }
        val resolvedMetadataName = metadataClassName
            ?: error("Không tìm thấy lớp metadata giọng đọc trong runtime tích hợp")
        val resolvedGenderName = genderEnumClassName
            ?: error("Không tìm thấy enum giới tính giọng đọc trong runtime tích hợp")
        val metadataClass = loader.loadClass(resolvedMetadataName)

        // 3. Engine factory method (engineEnum -> EngineInterface) + pathClass
        var engineFactoryClassName: String? = null
        var engineFactoryMethodName: String? = null
        var pathClass: Class<*>? = null

        val factoryCandidates = index.methods
            .asSequence()
            .filter { m ->
                m.classDesc in index.definedClasses &&
                    m.name != "<init>" &&
                    m.name != "<clinit>" &&
                    m.paramDescs.size == 1 &&
                    m.paramDescs[0] == engineEnumDesc &&
                    m.returnDesc.startsWith("L") &&
                    m.returnDesc != engineEnumDesc &&
                    !m.returnDesc.startsWith("Ljava/") &&
                    !m.returnDesc.startsWith("Lkotlin/")
            }
            .distinctBy { it.classDesc to it.name }
            .sortedBy { if ('/' in it.classDesc) 1 else 0 }
            .toList()

        for (candidate in factoryCandidates) {
            val factoryClass = runCatching { loader.loadClass(descriptorToClassName(candidate.classDesc)) }.getOrNull()
                ?: continue
            val m = runCatching { findMethod(factoryClass, candidate.name, engineEnumClass) }.getOrNull()
                ?: continue
            val invocable = Modifier.isStatic(m.modifiers) ||
                runCatching { findSingletonInstance(factoryClass, loader) != null }.getOrDefault(false)
            if (!invocable) continue
            val retType = m.returnType
            val synthMethod = findSynthesizeMethod(retType, continuationClass) ?: continue
            val loadMethod = retType.methods.firstOrNull { lm ->
                val lp = lm.parameterTypes
                lp.size == 3 &&
                    lp[0].isAssignableFrom(metadataClass) &&
                    !lp[1].isPrimitive &&
                    lp[2] == continuationClass
            } ?: continue
            if (synthMethod.parameterTypes.size == 7) {
                engineFactoryClassName = factoryClass.name
                engineFactoryMethodName = m.name
                pathClass = loadMethod.parameterTypes[1]
                break
            }
        }
        val resolvedEngineFactoryClass = engineFactoryClassName
            ?: error("Không tìm thấy factory khởi tạo engine giọng đọc trong runtime tích hợp")
        val resolvedEngineFactoryMethod = engineFactoryMethodName!!
        val resolvedPathClass = pathClass
            ?: error("Không tìm thấy kiểu đường dẫn model trong runtime tích hợp")

        // 4. Path factory method (String, boolean) -> pathClass
        val pathDesc = classNameToDescriptor(resolvedPathClass.name)
        var pathFactoryClassName: String? = null
        var pathFactoryMethodName: String? = null
        val pathFactoryCandidates = index.methods
            .asSequence()
            .filter { m ->
                m.classDesc in index.definedClasses &&
                    m.name != "<init>" &&
                    m.returnDesc == pathDesc &&
                    m.paramDescs.size == 2 &&
                    m.paramDescs[0] == "Ljava/lang/String;" &&
                    m.paramDescs[1] == "Z"
            }
            .distinctBy { it.classDesc to it.name }
            .toList()

        // Prefer static method first, then Companion/singleton instance method
        for (preferStatic in listOf(true, false)) {
            if (pathFactoryClassName != null) break
            for (candidate in pathFactoryCandidates) {
                val cls = runCatching { loader.loadClass(descriptorToClassName(candidate.classDesc)) }.getOrNull()
                    ?: continue
                val m = runCatching {
                    findMethod(cls, candidate.name, String::class.java, Boolean::class.javaPrimitiveType!!)
                }.getOrNull() ?: continue
                val isStatic = Modifier.isStatic(m.modifiers)
                if (preferStatic && !isStatic) continue
                if (!isStatic && runCatching { findSingletonInstance(cls, loader) }.getOrNull() == null) continue
                pathFactoryClassName = cls.name
                pathFactoryMethodName = m.name
                break
            }
        }
        val resolvedPathFactoryClass = pathFactoryClassName
            ?: error("Không tìm thấy factory đường dẫn model trong runtime tích hợp")
        val resolvedPathFactoryMethod = pathFactoryMethodName!!

        // 5. BaseContinuationImpl
        val baseContinuationCandidates = index.methods
            .asSequence()
            .filter { m ->
                m.classDesc in index.definedClasses &&
                    m.name == "invokeSuspend" &&
                    m.returnDesc == "Ljava/lang/Object;" &&
                    m.paramDescs.size == 1 &&
                    m.paramDescs[0] == "Ljava/lang/Object;"
            }
            .map { descriptorToClassName(it.classDesc) }
            .distinct()
            .toList()

        val baseContinuationClass = baseContinuationCandidates.firstNotNullOfOrNull { name ->
            runCatching {
                val cls = loader.loadClass(name)
                if (!Modifier.isAbstract(cls.modifiers) || !continuationClass.isAssignableFrom(cls)) return@runCatching null
                cls.getDeclaredConstructor(continuationClass)
                val invokeMethod = cls.getDeclaredMethod("invokeSuspend", Any::class.java)
                if (Modifier.isAbstract(invokeMethod.modifiers)) cls else null
            }.getOrNull()
        } ?: error("Không tìm thấy BaseContinuationImpl trong runtime tích hợp")

        // 6. EmptyCoroutineContext
        val coroutineContextClass = continuationClass.getMethod("getContext").returnType
        val coroutineContextDesc = classNameToDescriptor(coroutineContextClass.name)
        val emptyContextCandidates = LinkedHashSet<String>().apply {
            add("kotlin.coroutines.EmptyCoroutineContext")
            index.classDefs
                .filter { coroutineContextDesc in it.interfaceDescs }
                .forEach { add(descriptorToClassName(it.classDesc)) }
            index.fields
                .filter { it.classDesc in index.definedClasses && it.classDesc == it.typeDesc && '/' !in it.classDesc }
                .forEach { add(descriptorToClassName(it.classDesc)) }
        }
        var emptyContextClassName: String? = null
        var emptyContextFieldName: String? = null
        for (name in emptyContextCandidates) {
            val match = runCatching {
                val cls = loader.loadClass(name)
                if (!coroutineContextClass.isAssignableFrom(cls) || !Serializable::class.java.isAssignableFrom(cls)) {
                    return@runCatching null
                }
                cls.declaredFields.firstNotNullOfOrNull { f ->
                    if (!Modifier.isStatic(f.modifiers) || !coroutineContextClass.isAssignableFrom(f.type)) {
                        return@firstNotNullOfOrNull null
                    }
                    f.isAccessible = true
                    val value = f.get(null) ?: return@firstNotNullOfOrNull null
                    if (value.toString() == "EmptyCoroutineContext") cls.name to f.name else null
                }
            }.getOrNull()
            if (match != null) {
                emptyContextClassName = match.first
                emptyContextFieldName = match.second
                break
            }
        }
        val resolvedEmptyContextClass = emptyContextClassName
            ?: error("Không tìm thấy EmptyCoroutineContext trong runtime tích hợp")
        val resolvedEmptyContextField = emptyContextFieldName!!

        // 7. CoroutineSingletons (COROUTINE_SUSPENDED)
        var suspendedClassName: String? = null
        var suspendedFieldName: String? = null
        val suspendedCandidates = listOf("kotlin.coroutines.intrinsics.CoroutineSingletons") + enumClassNames
        for (name in suspendedCandidates) {
            val match = runCatching {
                val cls = loader.loadClass(name)
                if (!cls.isEnum) return@runCatching null
                val suspendedConst = cls.enumConstants?.firstOrNull { (it as? Enum<*>)?.name == "COROUTINE_SUSPENDED" }
                    ?: return@runCatching null
                val fieldName = cls.declaredFields.firstOrNull { f ->
                    Modifier.isStatic(f.modifiers) &&
                        runCatching { f.isAccessible = true; f.get(null) === suspendedConst }.getOrDefault(false)
                }?.name ?: "a"
                cls.name to fieldName
            }.getOrNull()
            if (match != null) {
                suspendedClassName = match.first
                suspendedFieldName = match.second
                break
            }
        }
        val resolvedSuspendedClass = suspendedClassName
            ?: error("Không tìm thấy CoroutineSingletons trong runtime tích hợp")
        val resolvedSuspendedField = suspendedFieldName!!

        // 8. kotlin.Result$Failure
        var failureClassName: String? = null
        var failureFieldName: String? = null
        val failureCandidates = LinkedHashSet<String>().apply {
            add("kotlin.Result\$Failure")
            index.fields
                .filter { it.classDesc in index.definedClasses && it.typeDesc == "Ljava/lang/Throwable;" }
                .sortedBy { if ('/' in it.classDesc) 1 else 0 }
                .forEach { add(descriptorToClassName(it.classDesc)) }
        }
        val probe = RuntimeException("probe")
        for (name in failureCandidates) {
            val match = runCatching {
                val cls = loader.loadClass(name)
                if (!Serializable::class.java.isAssignableFrom(cls)) return@runCatching null
                val ctor = cls.getDeclaredConstructor(Throwable::class.java).apply { isAccessible = true }
                val instance = ctor.newInstance(probe)
                if (!instance.toString().startsWith("Failure(")) return@runCatching null
                val field = cls.declaredFields.firstOrNull { f ->
                    !Modifier.isStatic(f.modifiers) && Throwable::class.java.isAssignableFrom(f.type)
                } ?: return@runCatching null
                cls.name to field.name
            }.getOrNull()
            if (match != null) {
                failureClassName = match.first
                failureFieldName = match.second
                break
            }
        }

        // 9. Static Context holder fields in root-package obfuscated classes
        val contextHolders = index.fields
            .asSequence()
            .filter { f ->
                f.classDesc in index.definedClasses &&
                    f.typeDesc == "Landroid/content/Context;" &&
                    '/' !in f.classDesc
            }
            .map { descriptorToClassName(it.classDesc) to it.name }
            .distinct()
            .filter { (className, fieldName) ->
                runCatching {
                    val f = loader.loadClass(className).getDeclaredField(fieldName)
                    Modifier.isStatic(f.modifiers) && !Modifier.isFinal(f.modifiers)
                }.getOrDefault(false)
            }
            .toList()

        return DexProfile(
            label = "auto-discovered",
            engineEnum = engineEnumClass.name,
            genderEnum = resolvedGenderName,
            metadataClass = resolvedMetadataName,
            pathFactoryClass = resolvedPathFactoryClass,
            pathFactoryMethod = resolvedPathFactoryMethod,
            engineFactoryClass = resolvedEngineFactoryClass,
            engineFactoryMethod = resolvedEngineFactoryMethod,
            emptyContextClass = resolvedEmptyContextClass,
            emptyContextField = resolvedEmptyContextField,
            suspendedClass = resolvedSuspendedClass,
            suspendedField = resolvedSuspendedField,
            baseContinuation = classNameToDescriptor(baseContinuationClass.name),
            contextHolders = contextHolders,
            failureClass = failureClassName ?: "kotlin.Result\$Failure",
            failureField = failureFieldName ?: "a",
        )
    }

    private fun isEngineEnumClass(cls: Class<*>): Boolean {
        if (!cls.isEnum) return false
        val names = cls.enumConstants?.mapNotNull { (it as? Enum<*>)?.name }?.toSet().orEmpty()
        return KNOWN_ENGINE_NAMES.count { it in names } >= 4
    }

    private fun isGenderEnumClass(cls: Class<*>): Boolean {
        if (!cls.isEnum) return false
        val names = cls.enumConstants?.mapNotNull { (it as? Enum<*>)?.name }?.toSet().orEmpty()
        return REQUIRED_GENDER_NAMES.all { it in names }
    }

    private fun findMethod(cls: Class<*>, name: String, vararg params: Class<*>): Method =
        try {
            cls.getMethod(name, *params)
        } catch (_: NoSuchMethodException) {
            cls.getDeclaredMethod(name, *params)
        }

    private fun findSingletonInstance(cls: Class<*>, loader: ClassLoader): Any? {
        cls.declaredFields.firstOrNull { f ->
            Modifier.isStatic(f.modifiers) && cls.isAssignableFrom(f.type)
        }?.let { f ->
            f.isAccessible = true
            f.get(null)?.let { return it }
        }
        val enclosingName = cls.name.substringBeforeLast('$', "")
        if (enclosingName.isNotEmpty()) {
            runCatching { loader.loadClass(enclosingName) }.getOrNull()?.declaredFields?.firstOrNull { f ->
                Modifier.isStatic(f.modifiers) && cls.isAssignableFrom(f.type)
            }?.let { f ->
                f.isAccessible = true
                f.get(null)?.let { return it }
            }
        }
        return runCatching {
            cls.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        }.getOrNull()
    }

    private fun descriptorToClassName(desc: String): String =
        if (desc.startsWith("L") && desc.endsWith(";")) {
            desc.substring(1, desc.length - 1).replace('/', '.')
        } else {
            desc
        }

    private fun classNameToDescriptor(name: String): String = "L${name.replace('.', '/')};"

    private data class DexClassDef(
        val classDesc: String,
        val accessFlags: Int,
        val superDesc: String?,
        val interfaceDescs: List<String>,
    )

    private data class DexFieldDef(
        val classDesc: String,
        val typeDesc: String,
        val name: String,
    )

    private data class DexMethodDef(
        val classDesc: String,
        val name: String,
        val returnDesc: String,
        val paramDescs: List<String>,
    )

    private data class DexIndex(
        val definedClasses: Set<String>,
        val classDefs: List<DexClassDef>,
        val fields: List<DexFieldDef>,
        val methods: List<DexMethodDef>,
    )

    private fun scanDexArchives(dexArchives: List<File>): DexIndex {
        val definedClasses = HashSet<String>(8192)
        val classDefs = ArrayList<DexClassDef>(8192)
        val fields = ArrayList<DexFieldDef>(16384)
        val methods = ArrayList<DexMethodDef>(32768)

        for (archive in dexArchives) {
            ZipFile(archive).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.name.endsWith(".dex")) {
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        parseDexBytes(bytes, definedClasses, classDefs, fields, methods)
                    }
                }
            }
        }
        return DexIndex(definedClasses, classDefs, fields, methods)
    }

    private fun parseDexBytes(
        bytes: ByteArray,
        definedClasses: MutableSet<String>,
        classDefsOut: MutableList<DexClassDef>,
        fieldsOut: MutableList<DexFieldDef>,
        methodsOut: MutableList<DexMethodDef>,
    ) {
        if (bytes.size < 112) return
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() ||
            bytes[2] != 'x'.code.toByte() || bytes[3] != '\n'.code.toByte()
        ) return

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringIdsSize = buf.getInt(56)
        val stringIdsOff = buf.getInt(60)
        val typeIdsSize = buf.getInt(64)
        val typeIdsOff = buf.getInt(68)
        val protoIdsSize = buf.getInt(72)
        val protoIdsOff = buf.getInt(76)
        val fieldIdsSize = buf.getInt(80)
        val fieldIdsOff = buf.getInt(84)
        val methodIdsSize = buf.getInt(88)
        val methodIdsOff = buf.getInt(92)
        val classDefsSize = buf.getInt(96)
        val classDefsOff = buf.getInt(100)

        val strings = Array(stringIdsSize) { i ->
            val dataOff = buf.getInt(stringIdsOff + i * 4)
            readDexString(bytes, dataOff)
        }
        val types = Array(typeIdsSize) { i ->
            val descIdx = buf.getInt(typeIdsOff + i * 4)
            if (descIdx in strings.indices) strings[descIdx] else ""
        }
        val protoReturns = Array(protoIdsSize) { i ->
            val retIdx = buf.getInt(protoIdsOff + i * 12 + 4)
            if (retIdx in types.indices) types[retIdx] else ""
        }
        val protoParams = Array(protoIdsSize) { i ->
            val paramsOff = buf.getInt(protoIdsOff + i * 12 + 8)
            readTypeList(buf, paramsOff, types)
        }

        for (i in 0 until classDefsSize) {
            val off = classDefsOff + i * 32
            val classIdx = buf.getInt(off)
            if (classIdx !in types.indices) continue
            val classDesc = types[classIdx]
            val accessFlags = buf.getInt(off + 4)
            val superIdx = buf.getInt(off + 8)
            val superDesc = if (superIdx in types.indices) types[superIdx] else null
            val interfacesOff = buf.getInt(off + 12)
            val ifaceDescs = readTypeList(buf, interfacesOff, types)
            definedClasses.add(classDesc)
            classDefsOut.add(DexClassDef(classDesc, accessFlags, superDesc, ifaceDescs))
        }

        for (i in 0 until fieldIdsSize) {
            val off = fieldIdsOff + i * 8
            val classIdx = buf.getShort(off).toInt() and 0xFFFF
            val typeIdx = buf.getShort(off + 2).toInt() and 0xFFFF
            val nameIdx = buf.getInt(off + 4)
            if (classIdx in types.indices && typeIdx in types.indices && nameIdx in strings.indices) {
                fieldsOut.add(DexFieldDef(types[classIdx], types[typeIdx], strings[nameIdx]))
            }
        }

        for (i in 0 until methodIdsSize) {
            val off = methodIdsOff + i * 8
            val classIdx = buf.getShort(off).toInt() and 0xFFFF
            val protoIdx = buf.getShort(off + 2).toInt() and 0xFFFF
            val nameIdx = buf.getInt(off + 4)
            if (classIdx in types.indices && protoIdx in protoReturns.indices && nameIdx in strings.indices) {
                methodsOut.add(
                    DexMethodDef(
                        classDesc = types[classIdx],
                        name = strings[nameIdx],
                        returnDesc = protoReturns[protoIdx],
                        paramDescs = protoParams[protoIdx],
                    ),
                )
            }
        }
    }

    private fun readTypeList(buf: ByteBuffer, offset: Int, types: Array<String>): List<String> {
        if (offset <= 0 || offset + 4 > buf.limit()) return emptyList()
        val size = buf.getInt(offset)
        if (size <= 0 || offset + 4 + size * 2 > buf.limit()) return emptyList()
        return List(size) { j ->
            val idx = buf.getShort(offset + 4 + j * 2).toInt() and 0xFFFF
            if (idx in types.indices) types[idx] else ""
        }
    }

    private fun readDexString(bytes: ByteArray, startOffset: Int): String {
        if (startOffset < 0 || startOffset >= bytes.size) return ""
        var pos = startOffset
        // Skip ULEB128 utf16_size
        while (pos < bytes.size && (bytes[pos].toInt() and 0x80) != 0) {
            pos++
        }
        pos++ // skip final byte of ULEB128
        if (pos >= bytes.size) return ""
        val begin = pos
        while (pos < bytes.size && bytes[pos] != 0.toByte()) {
            pos++
        }
        return String(bytes, begin, pos - begin, Charsets.UTF_8)
    }
}
