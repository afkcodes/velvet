plugins { id("velvet.android.library") }

android { namespace = "codes.afk.velvet.core.testing" }

// Consumers use the fakes together with the test libraries they are written for, so those come along as `api`.
dependencies {
    api(projects.core.common)
    api(projects.core.data)
    api(projects.core.datastore)
    api(projects.core.model)
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
    api(libs.turbine)
}
