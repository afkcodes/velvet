package codes.afk.velvet.feature.settings.addon

/** Where the user can go from an add-on's page, supplied by the app: it owns the back stack. */
public class AddonPageNavigation(public val onBack: () -> Unit)
