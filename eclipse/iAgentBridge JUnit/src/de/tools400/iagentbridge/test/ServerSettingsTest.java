/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.tools400.iagentbridge.ServerSettings;
import de.tools400.iagentbridge.TokenFilePath;

public class ServerSettingsTest {

    private static final int PREFERENCE_PORT = 39196;

    private File home;
    private Properties properties;

    @Before
    public void setUp() throws IOException {
        home = Files.createTempDirectory("iagentbridge-test").toFile();
        properties = new Properties();
        properties.setProperty("user.home", home.getPath());
    }

    @After
    public void tearDown() {
        delete(home);
    }

    @Test
    public void testGetPort_preference() {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertEquals(PREFERENCE_PORT, settings.getPort());
        assertFalse(settings.isPortSetBySystemProperty());
    }

    @Test
    public void testGetPort_property() {

        properties.setProperty(ServerSettings.PROPERTY_PORT, " 39098 ");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertEquals(39098, settings.getPort());
        assertTrue(settings.isPortSetBySystemProperty());
    }

    @Test
    public void testGetPort_emptyProperty() {
        properties.setProperty(ServerSettings.PROPERTY_PORT, " ");
        assertEquals(PREFERENCE_PORT, new ServerSettings(properties, PREFERENCE_PORT).getPort());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testGetPort_notANumber() {
        properties.setProperty(ServerSettings.PROPERTY_PORT, "abc");
        new ServerSettings(properties, PREFERENCE_PORT).getPort();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testGetPort_propertyOutOfRange() {
        properties.setProperty(ServerSettings.PROPERTY_PORT, "70000");
        new ServerSettings(properties, PREFERENCE_PORT).getPort();
    }

    @Test
    public void testIsTestInstance() {
        assertFalse(new ServerSettings(properties, PREFERENCE_PORT).isTestInstance());
        for (String value : new String[] { "true", "TRUE", " true " }) {
            properties.setProperty(ServerSettings.PROPERTY_UI_TOOLS, value);
            assertTrue(value, new ServerSettings(properties, PREFERENCE_PORT).isTestInstance());
        }
        for (String value : new String[] { "false", " ", "yes" }) {
            properties.setProperty(ServerSettings.PROPERTY_UI_TOOLS, value);
            assertFalse(value, new ServerSettings(properties, PREFERENCE_PORT).isTestInstance());
        }
    }

    /**
     * A test instance shares the token file with the RDi, that started it: a
     * new token would lock out its clients.
     */
    @Test
    public void testRenewToken_testInstance() throws IOException {

        properties.setProperty(ServerSettings.PROPERTY_UI_TOOLS, "true");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        String token = settings.getToken();

        try {
            settings.renewToken();
            fail();
        } catch (IllegalStateException e) {
            assertEquals(token, settings.getToken());
        }
    }

    @Test
    public void testDefaultPort() {
        assertEquals(39096, ServerSettings.defaultPort(9, 6));
        assertEquals(39098, ServerSettings.defaultPort(9, 8));
        assertEquals(39099, ServerSettings.defaultPort(9, 9));
        assertEquals(39100, ServerSettings.defaultPort(10, 0));
    }

    @Test
    public void testDefaultPort_unknownVersion() {
        assertEquals(ServerSettings.DEFAULT_PORT, ServerSettings.defaultPort(0, 0));
        assertEquals(ServerSettings.DEFAULT_PORT, ServerSettings.defaultPort(9, 10));
        assertEquals(ServerSettings.DEFAULT_PORT, ServerSettings.defaultPort(100, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testGetPort_preferenceOutOfRange() {
        new ServerSettings(properties, 0).getPort();
    }

    @Test
    public void testIsServerEnabled_preference() {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertTrue(settings.isServerEnabled(true));
        assertFalse(settings.isServerEnabled(false));
        assertFalse(settings.isServerEnabledSetBySystemProperty());
    }

    @Test
    public void testIsServerEnabled_property() {

        properties.setProperty(ServerSettings.PROPERTY_SERVER_ENABLED, " FALSE ");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertFalse(settings.isServerEnabled(true));
        assertTrue(settings.isServerEnabledSetBySystemProperty());

        properties.setProperty(ServerSettings.PROPERTY_SERVER_ENABLED, "true");

        assertTrue(settings.isServerEnabled(false));
    }

    @Test
    public void testIsServerEnabled_emptyProperty() {
        properties.setProperty(ServerSettings.PROPERTY_SERVER_ENABLED, " ");
        assertTrue(new ServerSettings(properties, PREFERENCE_PORT).isServerEnabled(true));
    }

    @Test
    public void testIsServerEnabled_invalidProperty() {

        properties.setProperty(ServerSettings.PROPERTY_SERVER_ENABLED, "no");

        try {
            new ServerSettings(properties, PREFERENCE_PORT).isServerEnabled(true);
            fail("IllegalArgumentException expected");
        } catch (IllegalArgumentException e) {
            assertEquals("Invalid value of iagentbridge.serverEnabled: no", e.getMessage());
        }
    }

    @Test
    public void testGetServerName_suggested() {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertEquals("rdi096", settings.getServerName("rdi096"));
    }

    @Test
    public void testGetServerName_property() {

        properties.setProperty(ServerSettings.PROPERTY_SERVER_NAME, " rdi096test ");

        assertEquals("rdi096test", new ServerSettings(properties, PREFERENCE_PORT).getServerName("rdi096"));
    }

    @Test
    public void testGetServerName_emptyProperty() {

        properties.setProperty(ServerSettings.PROPERTY_SERVER_NAME, " ");

        assertEquals("rdi096", new ServerSettings(properties, PREFERENCE_PORT).getServerName("rdi096"));
    }

    @Test
    public void testGetServerName_invalidProperty() {

        String[] invalidNames = { "rdi096 test", "rdi096'test", "rdi096\"test", "rdi096$test",
            "a1234567890123456789012345678901234567890123456789012345678901234" };
        for (String name : invalidNames) {
            properties.setProperty(ServerSettings.PROPERTY_SERVER_NAME, name);
            try {
                String serverName = new ServerSettings(properties, PREFERENCE_PORT).getServerName("rdi096");
                fail("IllegalArgumentException expected for '" + name + "', got '" + serverName + "'");
            } catch (IllegalArgumentException e) {
                assertEquals("Invalid value of iagentbridge.serverName: " + name, e.getMessage());
            }
        }
    }

    @Test
    public void testGetToken_property() throws IOException {

        properties.setProperty(ServerSettings.PROPERTY_TOKEN, " abc ");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);

        assertEquals("abc", settings.getToken());
        assertTrue(settings.isTokenSetBySystemProperty());
        assertEquals("system property iagentbridge.token", settings.getTokenSource());
        assertFalse(settings.getTokenFile().exists());
    }

    @Test
    public void testGetToken_created() throws IOException {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        String token = settings.getToken();

        assertTrue(token, token.matches("[0-9a-f]{64}"));
        assertFalse(settings.isTokenSetBySystemProperty());
        assertEquals(new File(new File(home, ".iagentbridge"), "token"), settings.getTokenFile());
        assertEquals(settings.getTokenFile().getPath(), settings.getTokenSource());
        assertEquals(token, new ServerSettings(properties, PREFERENCE_PORT).getToken());
    }

    @Test
    public void testGetToken_existingFile() throws IOException {

        File file = new ServerSettings(properties, PREFERENCE_PORT).getTokenFile();
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), " 1234\r\n".getBytes(StandardCharsets.US_ASCII));

        assertEquals("1234", new ServerSettings(properties, PREFERENCE_PORT).getToken());
    }

    @Test
    public void testRenewToken() throws IOException {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        String oldToken = settings.getToken();

        String newToken = settings.renewToken();

        assertTrue(newToken, newToken.matches("[0-9a-f]{64}"));
        assertNotEquals(oldToken, newToken);
        assertEquals(newToken, new ServerSettings(properties, PREFERENCE_PORT).getToken());
    }

    @Test
    public void testRenewToken_withoutTokenFile() throws IOException {

        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        String token = settings.renewToken();

        assertEquals(token, settings.getToken());
    }

    @Test(expected = IllegalStateException.class)
    public void testRenewToken_property() throws IOException {
        properties.setProperty(ServerSettings.PROPERTY_TOKEN, "abc");
        new ServerSettings(properties, PREFERENCE_PORT).renewToken();
    }

    /**
     * The preference page names the token file by the home directory of the
     * shell, so that it does not show the name of the user, e.g. in the images
     * of the help.
     */
    @Test
    public void testGetTokenFilePath_windows() {

        properties.setProperty("os.name", "Windows 11");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        TokenFilePath path = settings.getTokenFilePath(environment("USERPROFILE", home.getPath()));

        assertTrue(path.isInHome());
        assertTrue(path.isWindows());
        assertEquals(".iagentbridge\\token", path.getPathInHome());
        assertEquals("%USERPROFILE%\\.iagentbridge\\token", path.getDisplayText());
        assertEquals(settings.getTokenFile().getPath(), path.getPath());
    }

    @Test
    public void testGetTokenFilePath_linux() {

        properties.setProperty("os.name", "Linux");
        TokenFilePath path = new ServerSettings(properties, PREFERENCE_PORT).getTokenFilePath(environment("HOME", home.getPath()));

        assertTrue(path.isInHome());
        assertFalse(path.isWindows());
        assertEquals(".iagentbridge/token", path.getPathInHome());
        assertEquals("~/.iagentbridge/token", path.getDisplayText());
    }

    @Test
    public void testGetTokenFilePath_macOS() {

        properties.setProperty("os.name", "Mac OS X");
        TokenFilePath path = new ServerSettings(properties, PREFERENCE_PORT).getTokenFilePath(environment("HOME", home.getPath()));

        assertEquals("~/.iagentbridge/token", path.getDisplayText());
    }

    /**
     * If '-Duser.home' changes the home directory of Java, the shell would not
     * find the token file by its home directory: the full path is shown.
     */
    @Test
    public void testGetTokenFilePath_otherHome() {

        properties.setProperty("os.name", "Windows 11");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        TokenFilePath path = settings.getTokenFilePath(environment("USERPROFILE", new File(home, "other").getPath()));

        assertFalse(path.isInHome());
        assertNull(path.getPathInHome());
        assertEquals(settings.getTokenFile().getPath(), path.getDisplayText());
    }

    @Test
    public void testGetTokenFilePath_noVariable() {

        properties.setProperty("os.name", "Windows 11");
        ServerSettings settings = new ServerSettings(properties, PREFERENCE_PORT);
        TokenFilePath path = settings.getTokenFilePath(Collections.<String, String> emptyMap());

        assertFalse(path.isInHome());
        assertEquals(settings.getTokenFile().getPath(), path.getDisplayText());
    }

    /**
     * Linux and macOS take the home directory of the shell from HOME, not from
     * USERPROFILE.
     */
    @Test
    public void testGetTokenFilePath_linuxWithoutHome() {

        properties.setProperty("os.name", "Linux");
        TokenFilePath path = new ServerSettings(properties, PREFERENCE_PORT).getTokenFilePath(environment("USERPROFILE", home.getPath()));

        assertFalse(path.isInHome());
    }

    private static Map<String, String> environment(String aName, String aValue) {

        Map<String, String> environment = new HashMap<>();
        environment.put(aName, aValue);

        return environment;
    }

    private static void delete(File aFile) {

        File[] children = aFile.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }

        aFile.delete();
    }
}
