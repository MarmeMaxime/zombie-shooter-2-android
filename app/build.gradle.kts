plugins { id("com.android.application") }

// Le dossier Java d'à côté, tel qu'il est ; publier.ps1 donne à la place une copie de son dernier commit (-Pjeu=…)
val code = file(providers.gradleProperty("jeu").getOrElse(rootProject.file("../zombie-shooter-2-java/code").path))

android {
    namespace = "fr.marme.zombieshooter2"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "fr.marme.zombieshooter2"
        minSdk = 29
        targetSdk = 37
        // 1.2 devient 10200
        versionName = rootProject.file("version.txt").readText().trim()
        versionCode = versionName!!.split(".").map { it.toInt() }.let { (0..3).fold(0) { n, i -> n * 100 + it.getOrElse(i) { 0 } } }   // 1.1.5.1 : 1010501
    }
    lint { checkReleaseBuilds = false }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    // La clé des joueurs n'est que sur le PC de l'auteur ; sans elle, on signe avec la clé de test d'Android Studio
    val cle = rootProject.file("cle/cle.properties")
    if (cle.exists()) signingConfigs.create("joueurs") {
        storeFile = rootProject.file("cle/joueurs.jks")
        storePassword = cle.readText().substringAfter("motdepasse=").trim()
        keyAlias = "jeu"
        keyPassword = storePassword
    }
    buildTypes { for (t in listOf(getByName("release"), getByName("debug"))) t.signingConfig = signingConfigs.findByName("joueurs") ?: signingConfigs.getByName("debug") }
    // Les mêmes images et les mêmes sons que sous Windows, sans copie. Les décors plus larges que tout téléphone restent à la maison.
    sourceSets["main"].resources.directories.add(code.resolve("ressources").path)
    packaging { resources { for (l in 1040..1440 step 40) excludes += "decors/*-$l.png"; excludes += "icone.png" } }
}

/** Prend le code du jeu dans code/src/jeu et ses sous-dossiers, et l'adapte au téléphone :
 *  - une classe réécrite dans src/main/java/jeu remplace celle du même dossier et du même nom ;
 *  - java.awt devient awt (nos classes de dessin pour Android) ;
 *  - les petites retouches de retouches.txt sont faites. Si un passage n'existe plus, la construction s'arrête et dit lequel. */
abstract class AdapterLeJeu : DefaultTask() {
    @get:InputDirectory abstract val jeu: DirectoryProperty
    @get:InputDirectory abstract val android: DirectoryProperty
    @get:InputFile abstract val retouches: RegularFileProperty
    @get:OutputDirectory abstract val sortie: DirectoryProperty

    @TaskAction fun adapter() {
        val but = sortie.get().asFile.resolve("jeu")
        but.deleteRecursively()
        but.mkdirs()
        val reecrites = android.get().asFile.let { d -> d.walk().filter { it.isFile }.map { it.relativeTo(d).invariantSeparatorsPath }.toSet() }
        // retouches.txt : « === dossier/Fichier.java », puis des paires « --- » ancien « +++ » nouveau
        val parFichier = mutableMapOf<String, MutableList<Pair<String, String>>>()
        for (partie in ("\n" + retouches.get().asFile.readText().replace("\r", "")).split("\n=== ").drop(1)) {
            val fichier = partie.substringBefore("\n").trim()
            for (r in partie.substringAfter("\n").split(Regex("(?m)^---\n")).drop(1)) {
                val (ancien, nouveau) = r.split(Regex("(?m)^\\+\\+\\+\n"), 2)
                parFichier.getOrPut(fichier) { mutableListOf() } += ancien.trimEnd('\n') to nouveau.trimEnd('\n')
            }
        }
        val source = jeu.get().asFile
        for (f in source.walk().filter { it.extension == "java" }) {
            val nom = f.relativeTo(source).invariantSeparatorsPath
            if (nom in reecrites) continue
            var t = f.readText().replace("\r", "")
            for ((ancien, nouveau) in parFichier.remove(nom).orEmpty()) {
                if (ancien.endsWith("\n…")) {   // … : jusqu'à la fin du fichier
                    val debut = ancien.removeSuffix("\n…")
                    if (debut !in t) throw GradleException("retouches.txt : passage introuvable dans $nom :\n$debut")
                    t = t.substringBefore(debut) + nouveau
                } else {
                    if (ancien !in t) throw GradleException("retouches.txt : passage introuvable dans $nom :\n$ancien")
                    t = t.replace(ancien, nouveau)
                }
            }
            t = t.replace("javax.sound.sampled", "awt.son").replace("java.awt", "awt")
                // Des méthodes que les téléphones d'avant Android 15 n'ont pas
                .replace(".getFirst()", ".get(0)").replace(".removeFirst()", ".remove(0)").replace(Regex("([\\w.]+)\\.getLast\\(\\)"), "$1.get($1.size() - 1)")
                .replace(Regex("([\\w.]+)\\.removeLast\\(\\)"), "$1.remove($1.size() - 1)")
                .replace(Regex(": ([^:;\n]+)\\.reversed\\(\\)\\)"), ": jeu.base.Anciens.envers($1))")
                .replace(".toList()", ".collect(java.util.stream.Collectors.toList())")
            but.resolve(nom).apply { parentFile.mkdirs() }.writeText(t)
        }
        if (parFichier.isNotEmpty()) throw GradleException("retouches.txt : fichiers introuvables ou réécrits : ${parFichier.keys}")
    }
}
val adapter = tasks.register<AdapterLeJeu>("adapterLeJeu") {
    jeu = code.resolve("src/jeu")
    android = file("src/main/java/jeu")
    retouches = file("retouches.txt")
}
androidComponents { onVariants { it.sources.java!!.addGeneratedSourceDirectory(adapter, AdapterLeJeu::sortie) } }
