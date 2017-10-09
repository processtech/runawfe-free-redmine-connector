package ru.runa.wfe.redmine;

import ru.runa.wfe.commons.PropertyResources;

public class RedmineProperties {
    private static final PropertyResources RESOURCES = new PropertyResources("redmine.properties", true, false);

    public static String getRedmineURL() {
        return RESOURCES.getStringPropertyNotNull("redmine.url");
    }

    public static String getRedmineApiKey() {
        return RESOURCES.getStringPropertyNotNull("redmine.apiKey");
    }
}
