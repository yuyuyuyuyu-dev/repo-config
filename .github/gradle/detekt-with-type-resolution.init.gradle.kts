val typeResolutionTaskName = Regex("detekt(Main|Test)([A-Z][A-Za-z0-9]*)?")

gradle.rootProject {
    tasks.register("detektWithTypeResolution") {
        dependsOn(
            provider {
                allprojects.flatMap { project ->
                    project.tasks.names
                        .filter { taskName ->
                            typeResolutionTaskName.matches(taskName) && !taskName.endsWith("SourceSet")
                        }.map { taskName -> project.tasks.named(taskName) }
                }
            },
        )
    }
}
