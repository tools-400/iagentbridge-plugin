/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.swt.SWT;
import org.eclipse.swt.SWTException;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.ImageComparison;
import de.tools400.iagentbridge.ui.model.ImageLanguage;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.SnapshotWriter;
import de.tools400.iagentbridge.ui.model.StableImage;
import de.tools400.iagentbridge.ui.model.TabGap;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.preferences.UiPreferences;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.ImagePixels;
import de.tools400.iagentbridge.ui.swt.ImageWidgets;
import de.tools400.iagentbridge.ui.swt.MarkPainter;
import de.tools400.iagentbridge.ui.swt.MarkTarget;
import de.tools400.iagentbridge.ui.swt.RenderingReader;
import de.tools400.iagentbridge.ui.swt.ShellPainter;
import de.tools400.iagentbridge.ui.swt.ShellPicker;
import de.tools400.iagentbridge.ui.swt.SizeCheck;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WidgetModelBuilder;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;
import de.tools400.iagentbridge.ui.swt.WindowPainter;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * Tool 'ui_screenshot': an image of a shell with its title bar, or of a
 * control, of the test instance, also when the window is covered, and the test
 * instance is never brought to the front. A shell is drawn by Windows with
 * PrintWindow, its title bar active by default; a control, or a shell with
 * 'titleBar': 'none', is drawn by the controls themselves; the active title bar
 * has the color of the call, else of the preferences, else none. With 'file' it
 * writes an image for the documentation in full size and is a step of the
 * journal; 'width' and 'height' set the size of the shell before; 'mark' draws
 * frames around widgets, in the style of the mark, of the preferences or of
 * Paint.NET.
 */
public class UiScreenshotTool extends AbstractUiTool {

    private static final String DESCRIPTION = "Returns a screenshot of a shell or a control of the test instance of RDi as PNG image " //$NON-NLS-1$
        + "and saves it in a file. The image is right, also when other windows cover the test instance; the test instance is not brought " //$NON-NLS-1$
        + "to the front. A shell has its title bar and menu bar ('titleBar'), a control ('ref') is an area without title bar. With 'file' " //$NON-NLS-1$
        + "the image is also written there in full size, e.g. for the documentation or a help page, and the call is a step of the journal, " //$NON-NLS-1$
        + "which ui_replay runs with 'screenshots': true; 'width' and 'height' set the size of the shell before, so that every image has the " //$NON-NLS-1$
        + "same size; a shell, that cannot have it, is an error. With 'file' the result of a shell names, what must be scrolled or is cut " //$NON-NLS-1$
        + "off, and the width, that leaves 'tabGap' pixels after the last tab; the image stays the same. 'mark' draws frames with round corners around widgets: around the " //$NON-NLS-1$
        + "visible text of a text field, combo, label or item, around box and text of a check box or radio button, around the whole " //$NON-NLS-1$
        + "control else; 'color', 'lineWidth', 'radius' and 'padding' (pixels between the area and the line) come from the mark, else from the " //$NON-NLS-1$
        + "page 'UI tools' of the preferences, by default color " + MarkStyle.hex(MarkStyle.DEFAULT_COLOR) + ", line " + MarkStyle.DEFAULT_LINE_WIDTH //$NON-NLS-1$ //$NON-NLS-2$
        + ", radius " + MarkStyle.DEFAULT_RADIUS + " and " + MarkArea.DEFAULT_PADDING + " pixels. An image under a folder nl/<language>, " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        + "the rule of the Eclipse help, is written only in a test instance of that language. No real host, system or user names, " //$NON-NLS-1$
        + "tokens or passwords in an image for the documentation." //$NON-NLS-1$
        + " Images for the documentation: ui_guide, topic images." + DESCRIPTION_SUFFIX; //$NON-NLS-1$

    private static final int MIN_SIZE = 100;
    private static final int MAX_SIZE = 10000;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"shell\":{\"type\":\"string\",\"description\":\"Reference or title of a shell. Default: the active shell.\"}," //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of a control, e.g. w17, instead of a shell: an area, e.g. a group, without title bar.\"}," //$NON-NLS-1$
        + "\"maxWidth\":{\"type\":\"integer\",\"description\":\"Wider images are scaled down to this width. Default: 1280.\"}," //$NON-NLS-1$
        + "\"returnImage\":{\"type\":\"boolean\",\"description\":\"Return the image in the result. false saves it only and returns " //$NON-NLS-1$
        + "the path, e.g. for screenshots for the developer, that you need not see; the folder keeps the newest " + ScreenshotFiles.KEEP //$NON-NLS-1$
        + " images. Default: true.\"}," //$NON-NLS-1$
        + "\"file\":{\"type\":\"string\",\"description\":\"Absolute path of a PNG file, to which the image is written in full size, " //$NON-NLS-1$
        + "without 'maxWidth'; an existing file is replaced, missing folders are created. Needs 'width' and 'height'.\"}," //$NON-NLS-1$
        + "\"width\":{\"type\":\"integer\",\"minimum\":" + MIN_SIZE + ",\"maximum\":" + MAX_SIZE //$NON-NLS-1$ //$NON-NLS-2$
        + ",\"description\":\"Width of the shell, set before the image, with 'height'. The shell keeps the size. Choose the smallest " //$NON-NLS-1$
        + "size, at which no hint says that something must be scrolled or is cut off; with tabs take the width that the hint names.\"}," //$NON-NLS-1$
        + "\"height\":{\"type\":\"integer\",\"minimum\":" + MIN_SIZE + ",\"maximum\":" + MAX_SIZE //$NON-NLS-1$ //$NON-NLS-2$
        + ",\"description\":\"Height of the shell, set before the image, with 'width'.\"}," //$NON-NLS-1$
        + "\"titleBar\":{\"type\":\"string\",\"enum\":[\"active\",\"inactive\",\"tinted\",\"none\"],\"description\":\"The title bar of a shell: " //$NON-NLS-1$
        + "active (default) - without the tint of Windows 11, the same at every run, needs RDi 9.8 or later; inactive - gray; tinted - " //$NON-NLS-1$
        + "active as Windows tints it, may differ by the place of the window and the wallpaper; none - only the content.\"}," //$NON-NLS-1$
        + "\"titleBarColor\":{\"type\":\"string\",\"description\":\"Color #RRGGBB of the active title bar. Default: the one of the page " //$NON-NLS-1$
        + "'UI tools' of the preferences (#EEF4F9 by default), if it sets one, else none: Windows draws the title bar without its tint, " //$NON-NLS-1$
        + "white with its default settings. Needs RDi 9.8 or later.\"}," //$NON-NLS-1$
        + "\"tabGap\":{\"type\":\"integer\",\"minimum\":" + TabGap.MIN + ",\"maximum\":" + TabGap.MAX //$NON-NLS-1$ //$NON-NLS-2$
        + ",\"description\":\"Pixels after the last tab of a folder, that the hints of an image with 'file' check. Default: the one " //$NON-NLS-1$
        + "of the page 'UI tools' of the preferences (" + TabGap.DEFAULT + " by default).\"}," //$NON-NLS-1$ //$NON-NLS-2$
        + "\"mark\":{\"type\":\"array\",\"description\":\"Frames around widgets of the image, e.g. [{\\\"ref\\\":\\\"w17\\\"}]. 'area': " //$NON-NLS-1$
        + "'text' frames the visible text, 'control' the whole control; default by the kind of the widget. 'padding': free pixels " //$NON-NLS-1$
        + "between the area and the line; 'color' #RRGGBB, 'lineWidth' and 'radius' in pixels; a missing value comes from the " //$NON-NLS-1$
        + "preferences, by default " + MarkArea.DEFAULT_PADDING + " pixels, color " + MarkStyle.hex(MarkStyle.DEFAULT_COLOR) + ", line " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        + MarkStyle.DEFAULT_LINE_WIDTH + ", radius " + MarkStyle.DEFAULT_RADIUS + ".\",\"items\":{\"type\":\"object\"," //$NON-NLS-1$ //$NON-NLS-2$
        + "\"properties\":{\"ref\":{\"type\":\"string\"},\"area\":{\"type\":\"string\",\"enum\":[\"text\",\"control\"]}," //$NON-NLS-1$
        + "\"padding\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":" + MarkArea.MAX_PADDING + "}," //$NON-NLS-1$ //$NON-NLS-2$
        + "\"color\":{\"type\":\"string\"}," //$NON-NLS-1$
        + "\"lineWidth\":{\"type\":\"integer\",\"minimum\":" + MarkStyle.MIN_LINE_WIDTH + ",\"maximum\":" + MarkStyle.MAX_LINE_WIDTH + "}," //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        + "\"radius\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":" + MarkStyle.MAX_RADIUS + "}},\"required\":[\"ref\"]}}}}"; //$NON-NLS-1$ //$NON-NLS-2$

    private static final String ARGUMENT_RETURN_IMAGE = "returnImage"; //$NON-NLS-1$
    private static final String ARGUMENT_SHELL = "shell"; //$NON-NLS-1$
    private static final String ARGUMENT_REF = "ref"; //$NON-NLS-1$
    private static final String ARGUMENT_MAX_WIDTH = "maxWidth"; //$NON-NLS-1$
    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$
    private static final String ARGUMENT_WIDTH = "width"; //$NON-NLS-1$
    private static final String ARGUMENT_HEIGHT = "height"; //$NON-NLS-1$
    private static final String ARGUMENT_TITLE_BAR = "titleBar"; //$NON-NLS-1$
    private static final String ARGUMENT_TITLE_BAR_COLOR = "titleBarColor"; //$NON-NLS-1$
    private static final String ARGUMENT_MARK = "mark"; //$NON-NLS-1$
    private static final String ARGUMENT_AREA = "area"; //$NON-NLS-1$
    private static final String ARGUMENT_TAB_GAP = "tabGap"; //$NON-NLS-1$

    private static final int DEFAULT_MAX_WIDTH = 1280;
    private static final int MIN_WIDTH = 100;
    private static final String MIME_PNG = "image/png"; //$NON-NLS-1$

    /**
     * Time, that Windows gets to draw a window again, after its size or its
     * title bar changed, before the image (300 ms in check K1 of phase 6)
     */
    private static final long PAINT_MILLIS = 300;

    /**
     * The title bar of the image of a shell.
     */
    public enum TitleBar {

        /** Active, without the tint of Windows 11 */
        ACTIVE ("active"), //$NON-NLS-1$

        /** Inactive, as a window in the background has it */
        INACTIVE ("inactive"), //$NON-NLS-1$

        /** Active, as Windows tints it by the wallpaper */
        TINTED ("tinted"), //$NON-NLS-1$

        /** None: only the content, drawn by the controls */
        NONE ("none"); //$NON-NLS-1$

        private final String text;

        TitleBar(String aText) {
            text = aText;
        }

        public String getText() {
            return text;
        }

        static TitleBar parse(String aText) {
            for (TitleBar titleBar : values()) {
                if (titleBar.text.equals(aText)) {
                    return titleBar;
                }
            }
            throw new IllegalArgumentException("Argument '" + ARGUMENT_TITLE_BAR + "' must be 'active', 'inactive', 'tinted' or 'none'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    @Override
    public String getName() {
        return UiToolNames.SCREENSHOT;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {
        return execute(anArguments, aHint -> {
            // The result names the hint.
        });
    }

    /**
     * Takes the screenshot. A hint, e.g. that the screen limited the size of
     * the shell of an image for the AI or that the title bar is missing, is the
     * first line of the result after the number of the journal and the failures
     * of earlier actions and goes to the consumer, too, so that ui_replay names
     * it.
     *
     * @param anArguments - arguments of the tool
     * @param aHints - gets the hint
     * @return result of the tool
     * @throws Exception if an argument is wrong, if a screenshot, that is not
     *         recorded - without 'file', in a step of ui_replay or before its
     *         entry exists -, fails unexpectedly, or if the thread is
     *         interrupted; a recorded one, that fails afterwards, returns an
     *         error with the number of its entry
     */
    McpToolResult execute(JsonObject anArguments, Consumer<String> aHints) throws Exception {
        return execute(anArguments, aHints, aCheck -> {
            // Only a step of ui_replay checks its image.
        });
    }

    /**
     * Takes the screenshot like {@link #execute(JsonObject, Consumer)}. A step
     * of ui_replay with 'screenshots': 'check' compares the image with its file
     * instead of writing it; the result of the comparison goes to the consumer
     * of the checks.
     *
     * @param anArguments - arguments of the tool
     * @param aHints - gets the hint
     * @param aChecks - gets the result of the comparison:
     *        {@link ImageComparison#SAME} or a text, that begins with
     *        {@link ImageComparison#DIFFERS}
     * @return result of the tool
     * @throws Exception like {@link #execute(JsonObject, Consumer)}
     */
    McpToolResult execute(JsonObject anArguments, Consumer<String> aHints, Consumer<String> aChecks) throws Exception {

        Request request = Request.parse(anArguments, markDefaults(anArguments, UiPreferences.getMarkStyle()),
            titleBarColorDefault(anArguments, UiPreferences.getTitleBarColor()), tabGapDefault(anArguments, UiPreferences.getTabGap()));
        if (request.getFile() != null) {
            String otherLanguage = ImageLanguage.check(request.getFile().getPath(), Platform.getNL());
            if (otherLanguage != null) {
                throw new IllegalArgumentException(otherLanguage);
            }
        }
        // An image for the documentation is a step of the journal; the steps
        // of ui_replay are not recorded.
        boolean recorded = request.getFile() != null && !UiArguments.isReplay(anArguments);
        boolean check = request.getFile() != null && UiArguments.isImageCheck(anArguments);

        Display display = getDisplay();
        Prepared prepared;
        try {
            prepared = UiThread.read(display, UI_TIMEOUT_SECONDS, () -> prepare(display, request, recorded ? anArguments : null), aLate -> {
                // This thread gave up: the title bar, the focus and the cues
                // become as before.
                if (aLate.activation != null) {
                    undo(aLate.activation);
                }
            });
        } catch (UiThreadBusyException e) {
            return busy(e);
        }

        Capture capture = null;
        try {
            if (prepared.waitForPaint) {
                // Outside of the UI thread: Windows draws the window again.
                Thread.sleep(PAINT_MILLIS);
            }
            if (request.getFile() == null) {
                capture = UiThread.read(display, UI_TIMEOUT_SECONDS, () -> paint(display, request, prepared, check, true));
            } else {
                capture = stable(display, request, prepared, check);
            }
        } catch (UiThreadBusyException e) {
            if (prepared.entry == null) {
                return busy(e);
            }
            return failedAfterRecord(getName(), prepared.entry, e);
        } finally {
            if (capture == null && prepared.activation != null && !display.isDisposed()) {
                // The image was not drawn: the title bar, the focus and the
                // cues become as before, when the UI thread is free.
                display.asyncExec(() -> undo(prepared.activation));
            }
        }
        if (capture.failure != null) {
            return failed(capture);
        }
        if (check) {
            return check(request.getFile(), capture, aHints, aChecks);
        }

        String journal = journalLine(capture.entry);
        String written;
        try {
            written = write(request.getFile(), capture.data, prepared.rendering);
        } catch (IOException e) {
            String text = "The image could not be written to " + request.getFile().getPath() + ": " + e; //$NON-NLS-1$ //$NON-NLS-2$
            setResult(capture.entry, text);
            return McpToolResult.error(journal + takePendingFailures() + text);
        } catch (RuntimeException | LinkageError e) {
            if (capture.entry == null) {
                throw e;
            }
            return failedAfterRecord(getName(), capture.entry, e);
        }
        setResult(capture.entry, JournalEntry.OK);

        // Scale and encode outside of the UI thread: ImageData and ImageLoader
        // need no display.
        int maxWidth = request.getMaxWidth();
        ImageData data;
        byte[] bytes;
        File file;
        try {
            data = ImageDataScaler.scaleToWidth(capture.data, maxWidth);
            bytes = png(data);
            file = ScreenshotFiles.save(ScreenshotFiles.getDirectory(), bytes, new Date());
        } catch (IOException | RuntimeException | LinkageError e) {
            if (capture.entry == null) {
                throw e;
            }
            return copyNotSaved(getName(), capture.entry, request.getFile(), e);
        }

        String text = journal + takePendingFailures() + hints(capture.hints, aHints) + "Screenshot of " + capture.description + ", " + data.width //$NON-NLS-1$ //$NON-NLS-2$
            + "x" + data.height //$NON-NLS-1$
            + " pixels" //$NON-NLS-1$
            + (capture.data.width > maxWidth ? " (scaled down from " + capture.data.width + "x" + capture.data.height + ")" : "") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + ", saved in " + file.getPath() + written; //$NON-NLS-1$

        return result(text, bytes, request.isReturnImage());
    }

    /**
     * Compares the image with its file instead of writing it ('screenshots':
     * 'check' of ui_replay) and saves it in full size in the folder of the
     * screenshots, so that an image, that differs, can be looked at.
     */
    private McpToolResult check(File aFile, Capture aCapture, Consumer<String> aHints, Consumer<String> aChecks) throws IOException {

        // Outside of the UI thread: ImageLoader needs no display.
        String result = compare(aCapture.data, aCapture.widgets, aFile);
        File copy = ScreenshotFiles.save(ScreenshotFiles.getDirectory(), png(aCapture.data), new Date());
        if (!ImageComparison.isSame(result)) {
            result += "; the image of this run: " + copy.getPath(); //$NON-NLS-1$
        }
        aChecks.accept(result);

        return McpToolResult.success(takePendingFailures() + hints(aCapture.hints, aHints) + "Screenshot of " + aCapture.description + ", " //$NON-NLS-1$ //$NON-NLS-2$
            + aCapture.data.width + "x" + aCapture.data.height + " pixels, saved in " + copy.getPath() + ", compared with " + aFile.getPath() //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + ": " + result); //$NON-NLS-1$
    }

    /**
     * Compares an image pixel by pixel with the image of its file.
     *
     * @param aData - the image
     * @param aWidgets - the areas of the widgets in the image
     * @param aFile - the file
     * @return {@link ImageComparison#SAME} or a text, that begins with
     *         {@link ImageComparison#DIFFERS}, also if there is no file or it
     *         cannot be read
     */
    static String compare(ImageData aData, List<ImageComparison.Area> aWidgets, File aFile) {

        if (!aFile.isFile()) {
            return ImageComparison.DIFFERS + ": there is no file"; //$NON-NLS-1$
        }
        ImageData file;
        try {
            file = new ImageLoader().load(aFile.getPath())[0];
        } catch (SWTException e) {
            return ImageComparison.DIFFERS + ": the file cannot be read: " + e.getMessage(); //$NON-NLS-1$
        }

        return ImageComparison.compare(ImagePixels.toArgb(aData), aData.width, aData.height, ImagePixels.toArgb(file), file.width, file.height,
            aWidgets);
    }

    /**
     * Passes the hints of an image to the consumer and returns them as a line
     * of the result.
     *
     * @return the line or an empty text without hints
     */
    private static String hints(List<String> aHints, Consumer<String> aConsumer) {

        if (aHints.isEmpty()) {
            return ""; //$NON-NLS-1$
        }
        String hint = join(aHints);
        aConsumer.accept(hint);

        return hint + "\n"; //$NON-NLS-1$
    }

    private static String join(List<String> aTexts) {
        StringBuilder text = new StringBuilder();
        for (String part : aTexts) {
            text.append(text.length() == 0 ? "" : " ").append(part); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }

    private static byte[] png(ImageData aData) {
        ImageLoader loader = new ImageLoader();
        loader.data = new ImageData[] { aData };
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        loader.save(png, SWT.IMAGE_PNG);
        return png.toByteArray();
    }

    /**
     * Writes the image in full size to a file for the documentation and creates
     * its missing folders.
     *
     * @return the text for the result, or an empty text without a file
     */
    private static String write(File aFile, ImageData aData, Rendering aRendering) throws IOException {

        if (aFile == null) {
            return ""; //$NON-NLS-1$
        }

        File parent = aFile.getAbsoluteFile().getParentFile();
        if (parent != null) {
            Files.createDirectories(parent.toPath());
        }
        Files.write(aFile.toPath(), png(aData));

        return written(aFile.getPath(), aData.width, aData.height, aRendering);
    }

    /**
     * Returns the text about an image for the documentation, that was written.
     *
     * @param aPath - path of the file
     * @param aWidth - width of the image
     * @param aHeight - height of the image
     * @param aRendering - the rendering, in which the image was taken, or
     *        <code>null</code>, if it could not be read
     * @return text
     */
    static String written(String aPath, int aWidth, int aHeight, Rendering aRendering) {
        return ", written in full size (" + aWidth + "x" + aHeight + " pixels) to " + aPath //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + (aRendering == null ? "" : ", rendered with " + aRendering); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the error of an image, whose drawing failed after it was
     * recorded: the result names the number of its entry.
     */
    private McpToolResult failed(Capture aCapture) {

        if (aCapture.failure instanceof IllegalArgumentException) {
            setResult(aCapture.entry, aCapture.failure.getMessage());
            return McpToolResult.error(journalLine(aCapture.entry) + takePendingFailures() + aCapture.failure.getMessage());
        }

        return failedAfterRecord(getName(), aCapture.entry, aCapture.failure);
    }

    /**
     * Returns the arguments for the journal: the shell is named by its scope -
     * a reference of a shell is valid in one session only, the title of a
     * window of the workbench changes with the perspective and the editor; the
     * file is the one, to which the image is written, e.g. 'C:/...' for
     * '/c/...' of Git Bash; the size of the image for the AI does not matter
     * for a script. The title bar of a shell is always named, so that ui_replay
     * draws it the same way, also if the default changes, and its color, also
     * one of the preferences; the marks are named by their scope and locator.
     *
     * @param anArguments - arguments of the tool
     * @param aRequest - the request read from them
     * @param aWindow - <code>true</code>, if the shell is a window of the
     *        workbench
     * @param aMarks - the marks for the journal, or <code>null</code> without
     *        marks
     * @return the arguments as JSON
     */
    static String journalArguments(JsonObject anArguments, Request aRequest, boolean aWindow, JsonArray aMarks) {

        JsonObject arguments = new JsonParser().parse(UiArguments.forJournal(anArguments)).getAsJsonObject();
        JsonElement shell = arguments.get(ARGUMENT_SHELL);
        if (aWindow || shell != null && shell.isJsonPrimitive() && ReplayStep.isReference(shell.getAsString())) {
            arguments.remove(ARGUMENT_SHELL);
        }
        if (aRequest.getFile() != null) {
            arguments.addProperty(ARGUMENT_FILE, aRequest.getFile().getPath());
        }
        arguments.remove(ARGUMENT_MAX_WIDTH);
        arguments.remove(ARGUMENT_RETURN_IMAGE);
        if (aMarks != null) {
            arguments.add(ARGUMENT_MARK, aMarks);
        }
        if (aRequest.getRef() == null) {
            if (aRequest.getTitleBarColor() != null) {
                arguments.addProperty(ARGUMENT_TITLE_BAR_COLOR, MarkStyle.hex(aRequest.getTitleBarColor().intValue()));
            }
            if (!arguments.has(ARGUMENT_TITLE_BAR)) {
                arguments.addProperty(ARGUMENT_TITLE_BAR, aRequest.getTitleBar().getText());
            }
        }

        return arguments.toString();
    }

    /**
     * Returns the text, that the size of a shell differs from the requested
     * one.
     *
     * @param aShellWidth - the width of the shell after setSize()
     * @param aShellHeight - the height of the shell after setSize()
     * @param aWidth - the requested width
     * @param aHeight - the requested height
     * @return text or <code>null</code>, if the shell has the requested size
     */
    static String sizeLimit(int aShellWidth, int aShellHeight, int aWidth, int aHeight) {

        if (aShellWidth == aWidth && aShellHeight == aHeight) {
            return null;
        }

        // Windows keeps a shell within the screen and not smaller than its
        // minimum size.
        String reason = aShellWidth < aWidth || aShellHeight < aHeight ? "the screen limits its size." : "it cannot be smaller."; //$NON-NLS-1$ //$NON-NLS-2$
        return "The shell is " + aShellWidth + " x " + aShellHeight + " instead of " + aWidth + " x " + aHeight + ": " + reason; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    /**
     * Returns the error of an image for the documentation, whose shell has not
     * the requested size: it would not look like the others.
     *
     * @param aSizeLimit - the text of {@link #sizeLimit(int, int, int, int)}
     * @return text
     */
    static String sizeError(String aSizeLimit) {
        return aSizeLimit + " The image is not written: give a size, that the shell can have."; //$NON-NLS-1$
    }

    /**
     * Returns the error, that the copy of a recorded image for the result could
     * not be made: the image for the documentation was written and its entry in
     * the journal stays OK, so the result names its number and says, that the
     * step must not be repeated. The exception goes to the error log.
     *
     * @param aTool - name of the tool
     * @param anEntry - the entry of the image
     * @param aFile - the image for the documentation
     * @param aFailure - the exception
     * @return error result
     */
    static McpToolResult copyNotSaved(String aTool, JournalEntry anEntry, File aFile, Throwable aFailure) {
        return errorAfterRecord(aTool, anEntry, "The image for the documentation was written to " + aFile.getPath() //$NON-NLS-1$
            + ", but its copy for this result could not be saved; do not repeat the step: ", aFailure); //$NON-NLS-1$
    }

    /**
     * Returns the result of the tool: the text with the image, or only the
     * text, if the image shall not be returned.
     *
     * @param aText - the text with the path of the saved image
     * @param aPng - the image as PNG
     * @param aReturnImage - <code>true</code>, if the result contains the image
     * @return result
     */
    static McpToolResult result(String aText, byte[] aPng, boolean aReturnImage) {

        if (!aReturnImage) {
            return McpToolResult.success(aText + "; the image is not returned (" + ARGUMENT_RETURN_IMAGE + ": false)."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return McpToolResult.success(aText).withImage(aPng, MIME_PNG);
    }

    /**
     * Finds the shell or control and the widgets of the marks, checks them,
     * sets the size of the shell, records the step, if the arguments of the
     * tool are given, and lets Windows draw the title bar as asked. Runs in the
     * UI thread. The checks of the shell, the marks, the title bar and the size
     * come before the step is recorded and the title bar changes; whether
     * Windows draws the window right and whether a frame lies in the image,
     * paint() finds out after it, and the entry is marked as failed then.
     */
    private Prepared prepare(Display aDisplay, Request aRequest, JsonObject anArguments) {

        String ref = aRequest.getRef();
        Control control;
        if (ref != null) {
            Widget widget = WidgetRefs.get(ref);
            if (!(widget instanceof Control)) {
                throw new IllegalArgumentException("Ref " + ref + " is an item, not a control. Use the reference of its tree, table or folder."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            control = (Control)widget;
            if (!control.isVisible()) {
                throw new IllegalArgumentException(notVisible(ref));
            }
        } else if (aRequest.getShell() != null) {
            control = ShellPicker.find(aDisplay, aRequest.getShell());
        } else {
            control = ShellPicker.activeShell(aDisplay);
            if (control == null) {
                throw new IllegalArgumentException(NO_VISIBLE_SHELL);
            }
        }

        List<MarkTarget> marks = new ArrayList<>();
        for (Mark mark : aRequest.getMarks()) {
            marks.add(MarkTarget.of(mark.getRef(), mark.getArea(), mark.getStyle(), control.getShell()));
        }

        boolean file = aRequest.getFile() != null;
        List<String> hints = new ArrayList<>();
        TitleBar titleBar = control instanceof Shell ? titleBar((Shell)control, aRequest, file, hints) : TitleBar.NONE;

        String sizeLimit = null;
        if (aRequest.getWidth() > 0) {
            Shell shell = control.getShell();
            shell.setSize(aRequest.getWidth(), aRequest.getHeight());
            Point size = shell.getSize();
            sizeLimit = sizeLimit(size.x, size.y, aRequest.getWidth(), aRequest.getHeight());
            if (sizeLimit != null) {
                if (file) {
                    throw new IllegalArgumentException(sizeError(sizeLimit));
                }
                hints.add(0, sizeLimit);
            }
        }

        boolean probed = false;
        if (file && control instanceof Shell) {
            probed = checkSize((Shell)control, aRequest.getTabGap(), hints);
        }

        // After the size: the parents show the widgets of the marks.
        for (MarkTarget mark : marks) {
            mark.checkVisible();
        }

        JournalEntry entry = anArguments == null ? null : record(control, aRequest, anArguments, marks);

        String description;
        if (control instanceof Shell) {
            description = "shell " + SnapshotWriter.quote(((Shell)control).getText()) + " [" + WidgetRefs.of(control) + "]" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + (titleBar == TitleBar.NONE ? " without title bar" : " with title bar (" + titleBar.getText() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } else {
            description = WidgetModelBuilder.typeName(control) + " [" + WidgetRefs.of(control) + "]"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        WindowPainter.Activation activation = null;
        try {
            // An image for the documentation without the focus, so that it is
            // the same in the foreground and behind; an image for the AI with
            // it, so that it does not change the state of the test.
            if (titleBar != TitleBar.NONE) {
                // Active or inactive, as asked, also if the window is the
                // other; without the keyboard cues.
                activation = WindowPainter.drawTitleBar((Shell)control, titleBar != TitleBar.INACTIVE, titleBar == TitleBar.ACTIVE,
                    aRequest.getTitleBarColor(), file);
                WindowPainter.redraw((Shell)control);
            } else {
                activation = WindowPainter.hideKeyboardCues(control.getShell(), file);
            }
        } catch (RuntimeException | LinkageError e) {
            if (activation != null) {
                // E.g. a listener of Paint threw an exception in redraw(),
                // which comes out of RedrawWindow without the handler of the
                // workbench of RDi 9.8: the title bar, the cues and the focus
                // become as before.
                undo(activation);
            }
            if (entry == null) {
                throw e;
            }
            return Prepared.failed(entry, e);
        }

        Rendering rendering = aRequest.getFile() == null ? null : rendering(aDisplay);
        return new Prepared(control, titleBar, marks, description, hints, entry, activation,
            titleBar != TitleBar.NONE || aRequest.getWidth() > 0 || probed, rendering);
    }

    /**
     * Checks the size of the shell of an image for the documentation (plan of
     * the size of dialogs for images): what must be scrolled or is cut off, and
     * the space after the last tab. The hints go to the result; the image does
     * not change. A failure of the check goes to the error log and is a hint:
     * the image is taken all the same. Runs in the UI thread.
     *
     * @return <code>true</code>, if the shell had another size for a while
     */
    private boolean checkSize(Shell aShell, int aTabGap, List<String> aHints) {
        SizeCheck check = new SizeCheck(aShell, aTabGap);
        try {
            aHints.addAll(check.run());
        } catch (RuntimeException | LinkageError e) {
            logError("The size of an image of " + getName() + " could not be checked.", e); //$NON-NLS-1$ //$NON-NLS-2$
            aHints.add("The size could not be checked: " + e + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return check.isProbed();
    }

    /**
     * Reads the rendering for the result of an image for the documentation
     * (review 1.8 of phase 6). Runs in the UI thread.
     *
     * @return rendering or <code>null</code>, if it cannot be read: the image
     *         is written all the same
     */
    private Rendering rendering(Display aDisplay) {
        try {
            return RenderingReader.read(aDisplay);
        } catch (RuntimeException | LinkageError e) {
            logError("The rendering of an image of " + getName() + " could not be read.", e); //$NON-NLS-1$ //$NON-NLS-2$
            return null;
        }
    }

    /**
     * Returns the title bar, that the image of a shell gets: the requested one,
     * if this RDi can draw it; for an image for the AI else the next best one
     * with a hint, for an image for the documentation an error.
     */
    private static TitleBar titleBar(Shell aShell, Request aRequest, boolean aFile, List<String> aHints) {
        return titleBar(aRequest.getTitleBar(), WindowPainter.isAvailable(), aShell.getMinimized(), aShell.getMaximized(),
            WindowPainter.canFixTitleBar(), SWT.getVersion(), aFile, aHints);
    }

    /**
     * Returns the title bar, that the image of a shell gets (review 1.10 of
     * phase 6): the requested one, if this RDi can draw it; for an image for
     * the AI else the next best one with a hint, for an image for the
     * documentation an error.
     *
     * @param aRequested - the requested title bar
     * @param aPrintWindow - whether the function PrintWindow is available
     * @param aMinimized - whether the shell is minimized
     * @param aMaximized - whether the shell is maximized
     * @param aCanFix - whether an active title bar can be drawn without the
     *        tint of Windows 11
     * @param aSwtVersion - the version of SWT, for the text
     * @param aFile - whether the image is one for the documentation
     * @param aHints - gets the hint
     * @return title bar
     * @throws IllegalArgumentException if an image for the documentation cannot
     *         get the requested title bar
     */
    static TitleBar titleBar(TitleBar aRequested, boolean aPrintWindow, boolean aMinimized, boolean aMaximized, boolean aCanFix, int aSwtVersion,
        boolean aFile, List<String> aHints) {

        TitleBar titleBar = aRequested;
        if (titleBar == TitleBar.NONE) {
            return titleBar;
        }

        String missing = null;
        TitleBar instead = TitleBar.NONE;
        if (!aPrintWindow) {
            missing = "the title bar needs the function PrintWindow of Windows, that is not available"; //$NON-NLS-1$
        } else if (aMinimized) {
            missing = "the shell is minimized, restore it"; //$NON-NLS-1$
        } else if (aMaximized) {
            // Its window reaches over the edges of the screen (review F1.1 of
            // phase 6).
            missing = "the shell is maximized, restore it"; //$NON-NLS-1$
        } else if (titleBar == TitleBar.ACTIVE && !aCanFix) {
            missing = "the title bar 'active' needs the function DwmSetWindowAttribute, that SWT " + aSwtVersion //$NON-NLS-1$
                + " of this RDi lacks (RDi 9.8 or later has it): give 'titleBar': 'inactive', 'tinted' or 'none'"; //$NON-NLS-1$
            instead = TitleBar.TINTED;
        }
        if (missing == null) {
            return titleBar;
        }
        if (aFile) {
            throw new IllegalArgumentException("No image: " + missing + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        aHints.add("The title bar is " + instead.getText() + ": " + missing + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        return instead;
    }

    /**
     * Takes the image for the documentation, when the user interface has become
     * quiet ({@link StableImage}): after the jobs of the workbench are idle,
     * until two pictures one after the other are the same, at most
     * {@link StableImage#LIMIT_MILLIS}; else the last picture with a hint.
     * Waits outside of the UI thread: a UIJob runs in it, and a loop there
     * would hold up the jobs. All pictures wait for a busy UI thread together
     * at most {@link #UI_TIMEOUT_SECONDS}, like the one picture without file; a
     * picture after that time waits one second more. The title bar, the focus
     * and the cues become as before after the last picture.
     */
    private Capture stable(Display aDisplay, Request aRequest, Prepared aPrepared, boolean aCheck) throws Exception {

        long uiDeadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(UI_TIMEOUT_SECONDS);
        StableImage.Camera<Capture> camera = new StableImage.Camera<Capture>() {

            @Override
            public Capture take() throws Exception {
                int seconds = ReplayEnvironment.uiSeconds(uiDeadline - System.currentTimeMillis());
                return UiThread.read(aDisplay, seconds, () -> paint(aDisplay, aRequest, aPrepared, aCheck, false));
            }

            @Override
            public boolean isSame(Capture aFirst, Capture aSecond) {
                return aFirst.data.width == aSecond.data.width && aFirst.data.height == aSecond.data.height
                    && Arrays.equals(ImagePixels.toArgb(aFirst.data), ImagePixels.toArgb(aSecond.data));
            }

            @Override
            public boolean isFinal(Capture aPicture) {
                return aPicture.failure != null;
            }
        };

        try {
            StableImage.Result<Capture> result = StableImage.take(camera, new StableImage.Environment() {

                @Override
                public long currentMillis() {
                    return System.currentTimeMillis();
                }

                @Override
                public void sleep(long aMillis) throws InterruptedException {
                    Thread.sleep(aMillis);
                }

                @Override
                public boolean isIdle() {
                    return Job.getJobManager().isIdle();
                }
            });
            Capture capture = result.getPicture();
            if (result.getHint() != null && capture.failure == null) {
                capture.hints.add(result.getHint());
            }
            return capture;
        } finally {
            if (aPrepared.activation != null && !aDisplay.isDisposed()) {
                // After the last picture, when the UI thread is free; undo()
                // restores only once.
                aDisplay.asyncExec(() -> undo(aPrepared.activation));
            }
        }
    }

    /**
     * Draws the shell or the control and the marks, and lets Windows draw the
     * title bar as before, unless more pictures follow. Runs in the UI thread.
     * An exception of the drawing after the step was recorded is returned with
     * the entry, so that the result names its number. For the check of an image
     * it also finds the areas of the widgets in it.
     */
    private Capture paint(Display aDisplay, Request aRequest, Prepared aPrepared, boolean aCheck, boolean aUndo) {

        if (aPrepared.failure != null) {
            return Capture.failed(aPrepared.entry, aPrepared.failure);
        }

        List<String> hints = new ArrayList<>(aPrepared.hints);
        try {
            ImageData data = null;
            Point origin = null;
            PixelRect inside = null;
            Control control = aPrepared.control;
            if (aPrepared.titleBar != TitleBar.NONE) {
                WindowPainter.Painted painted = WindowPainter.paint((Shell)control);
                if (painted.getImage() == null) {
                    withoutTitleBar(painted.getReason(), aRequest.getFile() != null, hints);
                } else {
                    data = painted.getImage();
                    origin = painted.getOrigin();
                    inside = painted.getInside();
                }
            }
            if (data == null) {
                data = ShellPainter.paint(control);
                if (control instanceof Shell) {
                    Rectangle client = ((Shell)control).getClientArea();
                    origin = control.toDisplay(client.x, client.y);
                } else {
                    origin = aDisplay.map(control.getParent(), null, control.getLocation());
                }
                inside = new PixelRect(0, 0, data.width, data.height);
            }

            List<PixelRect> frames = new ArrayList<>();
            List<MarkStyle> styles = new ArrayList<>();
            int[] rgb = aPrepared.marks.isEmpty() ? null : ImagePixels.toRgb(data);
            for (MarkTarget mark : aPrepared.marks) {
                frames.add(mark.frame(rgb, data.width, data.height, inside, origin, hints));
                styles.add(mark.getStyle());
            }
            data = MarkPainter.draw(aDisplay, data, frames, styles);
            List<ImageComparison.Area> widgets = aCheck ? ImageWidgets.of(control, origin) : Collections.<ImageComparison.Area> emptyList();

            return Capture.painted(data, aPrepared.description, hints, widgets, aPrepared.entry);
        } catch (RuntimeException | LinkageError e) {
            if (aPrepared.entry == null) {
                throw e;
            }
            return Capture.failed(aPrepared.entry, e);
        } finally {
            if (aUndo && aPrepared.activation != null) {
                undo(aPrepared.activation);
            }
        }
    }

    /**
     * Handles an image of a shell, that Windows did not draw right (review 1.10
     * of phase 6): an error for an image for the documentation, else a hint;
     * the controls draw the image then without title bar.
     *
     * @param aReason - why there is no image of the window
     * @param aFile - whether the image is one for the documentation
     * @param aHints - gets the hint
     * @throws IllegalArgumentException for an image for the documentation
     */
    static void withoutTitleBar(String aReason, boolean aFile, List<String> aHints) {
        if (aFile) {
            throw new IllegalArgumentException("No image with the title bar: " + aReason + ". Give 'titleBar': 'none' for the content only."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        aHints.add("The image has no title bar: " + aReason + "."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Lets Windows draw the title bar and the keyboard cues as before the image
     * and gives the focus back. A failure goes to the error log: the image is
     * taken, only the title bar may stay active until the window is activated
     * or deactivated again, the cues hidden until the next key, and the window
     * without the focus until a click or its next activation.
     */
    private void undo(WindowPainter.Activation anActivation) {
        try {
            anActivation.undo();
        } catch (RuntimeException | LinkageError e) {
            logError("The title bar, the focus or the keyboard cues of a window could not be restored after an image of " + getName() + ".", e); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Records the image in the journal: a control with its locator, a shell by
     * its scope, the marks with their scopes and locators. Runs in the UI
     * thread.
     */
    private JournalEntry record(Control aControl, Request aRequest, JsonObject anArguments, List<MarkTarget> aMarks) {

        WorkbenchScopeFinder scopes = new WorkbenchScopeFinder();
        JsonArray marks = null;
        if (!aMarks.isEmpty()) {
            marks = new JsonArray();
            for (MarkTarget mark : aMarks) {
                marks.add(mark.getTarget().markOf(scopes, mark.getArea() == null ? null : mark.getArea().getText(), mark.getStyle()));
            }
        }
        if (aRequest.getRef() != null) {
            return ActionTarget.of(aControl).record(getJournal(), scopes, getName(), journalArguments(anArguments, aRequest, false, marks));
        }

        // ui_replay takes the active shell for a step of a window of the
        // workbench, after it has checked, that the window is active.
        Shell shell = (Shell)aControl;
        Scope scope = scopes.scopeOf(shell);
        return getJournal().add(getName(), journalArguments(anArguments, aRequest, scopes.isWindow(shell), marks),
            JournalTarget.of(ARGUMENT_SHELL, shell.getText()).inShell(shell.getText()).inScope(scope == null ? null : scope.getText()));
    }

    /**
     * Returns the text for a control, that is not visible.
     *
     * @param aRef - the reference of the control
     * @return text
     */
    static String notVisible(String aRef) {
        return "Ref " + aRef + " is not visible. Make it visible first, or take a screenshot of its shell."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The shell or control, that is drawn, after the checks; the step in the
     * journal, the title bar, that Windows draws active until the image is
     * taken, the focus, that was taken away, and the hidden keyboard cues; or
     * the exception, with which this failed after the step was recorded.
     */
    private static final class Prepared {

        private final Control control;
        private final TitleBar titleBar;
        private final List<MarkTarget> marks;
        private final String description;
        private final List<String> hints;
        private final JournalEntry entry;
        private final WindowPainter.Activation activation;
        private final boolean waitForPaint;
        private final Rendering rendering;
        private final Throwable failure;

        private Prepared(Control aControl, TitleBar aTitleBar, List<MarkTarget> aMarks, String aDescription, List<String> aHints,
            JournalEntry anEntry, WindowPainter.Activation anActivation, boolean aWaitForPaint, Rendering aRendering) {
            this(aControl, aTitleBar, aMarks, aDescription, aHints, anEntry, anActivation, aWaitForPaint, aRendering, null);
        }

        private Prepared(Control aControl, TitleBar aTitleBar, List<MarkTarget> aMarks, String aDescription, List<String> aHints,
            JournalEntry anEntry, WindowPainter.Activation anActivation, boolean aWaitForPaint, Rendering aRendering, Throwable aFailure) {
            control = aControl;
            titleBar = aTitleBar;
            marks = aMarks;
            description = aDescription;
            hints = aHints;
            entry = anEntry;
            activation = anActivation;
            waitForPaint = aWaitForPaint;
            rendering = aRendering;
            failure = aFailure;
        }

        static Prepared failed(JournalEntry anEntry, Throwable aFailure) {
            return new Prepared(null, TitleBar.NONE, Collections.<MarkTarget> emptyList(), null, Collections.<String> emptyList(), anEntry, null,
                false, null, aFailure);
        }
    }

    /**
     * The image of a shell or a control with its description and hints, for the
     * check of an image also the areas of its widgets, or the exception, with
     * which drawing it failed; and its entry of the journal.
     */
    private static final class Capture {

        private final ImageData data;
        private final String description;
        private final List<String> hints;
        private final List<ImageComparison.Area> widgets;
        private final JournalEntry entry;
        private final Throwable failure;

        private Capture(ImageData aData, String aDescription, List<String> aHints, List<ImageComparison.Area> aWidgets, JournalEntry anEntry,
            Throwable aFailure) {
            data = aData;
            description = aDescription;
            hints = aHints;
            widgets = aWidgets;
            entry = anEntry;
            failure = aFailure;
        }

        static Capture painted(ImageData aData, String aDescription, List<String> aHints, List<ImageComparison.Area> aWidgets, JournalEntry anEntry) {
            return new Capture(aData, aDescription, aHints, aWidgets, anEntry, null);
        }

        static Capture failed(JournalEntry anEntry, Throwable aFailure) {
            return new Capture(null, null, Collections.<String> emptyList(), Collections.<ImageComparison.Area> emptyList(), anEntry, aFailure);
        }
    }

    /**
     * Returns the defaults of the marks of an image (plan of the marks): for a
     * step of a script the defaults of the code, so that a changed preference
     * does not change the image of a script, that names no values; else the
     * defaults, that the forwarding RDi passes, else the preferences of this
     * test instance.
     *
     * @param anArguments - arguments of the tool
     * @param aPreferences - the preferences of this RDi
     * @return the defaults, with all values
     * @throws IllegalArgumentException if the passed defaults are wrong
     */
    static MarkStyle markDefaults(JsonObject anArguments, MarkStyle aPreferences) {

        if (UiArguments.isReplay(anArguments)) {
            return MarkStyle.DEFAULT;
        }
        JsonElement forwarded = anArguments.get(UiArguments.ARGUMENT_MARK_DEFAULTS);
        if (forwarded != null && forwarded.isJsonObject()) {
            return MarkStyle.fromJson(forwarded.getAsJsonObject()).orElse(MarkStyle.DEFAULT);
        }

        return aPreferences;
    }

    /**
     * Returns the color of the active title bar of an image, that names none,
     * like the defaults of the marks: for a step of a script none, so that a
     * changed preference does not change the image of a script, that names no
     * color; else the color, that the forwarding RDi passes, else the
     * preference of this test instance. Without a color Windows draws the title
     * bar without its tint, as before.
     *
     * @param anArguments - arguments of the tool
     * @param aPreference - the preference of this RDi as RGB, or
     *        <code>null</code> for none
     * @return color as RGB, or <code>null</code> for none
     * @throws IllegalArgumentException if the passed color is wrong
     */
    static Integer titleBarColorDefault(JsonObject anArguments, Integer aPreference) {

        if (UiArguments.isReplay(anArguments)) {
            return null;
        }
        if (anArguments.has(UiArguments.ARGUMENT_TITLE_BAR_COLOR_DEFAULT)) {
            JsonElement forwarded = anArguments.get(UiArguments.ARGUMENT_TITLE_BAR_COLOR_DEFAULT);
            String text = forwarded.isJsonPrimitive() && forwarded.getAsJsonPrimitive().isString() ? forwarded.getAsString() : null;
            if (text != null && text.isEmpty()) {
                return null;
            }
            Integer color = MarkStyle.parseHex(text);
            if (color == null) {
                throw new IllegalArgumentException(
                    "Argument '" + UiArguments.ARGUMENT_TITLE_BAR_COLOR_DEFAULT + "' must be a color #RRGGBB or empty."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return color;
        }

        return aPreference;
    }

    /**
     * Returns the space after the last tab of an image, that names none, like
     * the defaults of the marks: for a step of a script the default of the
     * code; else the space, that the forwarding RDi passes, else the preference
     * of this test instance. It changes only the hints, not the image.
     *
     * @param anArguments - arguments of the tool
     * @param aPreference - the preference of this RDi
     * @return pixels
     * @throws IllegalArgumentException if the passed space is wrong
     */
    static int tabGapDefault(JsonObject anArguments, int aPreference) {

        if (UiArguments.isReplay(anArguments)) {
            return TabGap.DEFAULT;
        }
        if (anArguments.has(UiArguments.ARGUMENT_TAB_GAP_DEFAULT)) {
            return tabGap(anArguments, UiArguments.ARGUMENT_TAB_GAP_DEFAULT);
        }

        return aPreference;
    }

    private static int tabGap(JsonObject anArguments, String aName) {
        int tabGap = ToolArguments.getInt(anArguments, aName, TabGap.DEFAULT, TabGap.MIN);
        if (tabGap > TabGap.MAX) {
            throw new IllegalArgumentException("Argument '" + aName + "' must be at most " + TabGap.MAX + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        return tabGap;
    }

    /**
     * A mark of the arguments: the reference of a widget, the area, that its
     * frame encloses, and the style of the frame.
     */
    static final class Mark {

        private final String ref;
        private final MarkArea.Area area;
        private final MarkStyle style;

        private Mark(String aRef, MarkArea.Area anArea, MarkStyle aStyle) {
            ref = aRef;
            area = anArea;
            style = aStyle;
        }

        String getRef() {
            return ref;
        }

        /**
         * Returns the area, that the frame encloses.
         *
         * @return area or <code>null</code> for the default of the widget
         */
        MarkArea.Area getArea() {
            return area;
        }

        /**
         * Returns the style of the frame: the values of the mark, the others
         * from the defaults.
         *
         * @return style with all its values
         */
        MarkStyle getStyle() {
            return style;
        }
    }

    /**
     * The arguments of ui_screenshot.
     */
    static final class Request {

        private static final String MARKS_INVALID = "Argument '" + ARGUMENT_MARK //$NON-NLS-1$
            + "' must be an array of objects with 'ref' and optionally 'area', 'padding', 'color', 'lineWidth' and 'radius', " //$NON-NLS-1$
            + "e.g. [{\"ref\":\"w17\",\"area\":\"text\"}]."; //$NON-NLS-1$

        private final String shell;
        private final String ref;
        private final int maxWidth;
        private final boolean returnImage;
        private final File file;
        private final int width;
        private final int height;
        private final TitleBar titleBar;
        private final Integer titleBarColor;
        private final List<Mark> marks;
        private final int tabGap;

        private Request(String aShell, String aRef, int aMaxWidth, boolean aReturnImage, File aFile, int aWidth, int aHeight, TitleBar aTitleBar,
            Integer aTitleBarColor, List<Mark> aMarks, int aTabGap) {
            shell = aShell;
            ref = aRef;
            maxWidth = aMaxWidth;
            returnImage = aReturnImage;
            file = aFile;
            width = aWidth;
            height = aHeight;
            titleBar = aTitleBar;
            titleBarColor = aTitleBarColor;
            marks = aMarks;
            tabGap = aTabGap;
        }

        /**
         * Reads the arguments, the marks with the default style of the code and
         * the active title bar without a color and the default space after the
         * last tab: a short form for the tests; the tool reads them with its
         * defaults ({@link #parse(JsonObject, MarkStyle, Integer, int)}).
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments) {
            return parse(anArguments, MarkStyle.DEFAULT, null, TabGap.DEFAULT);
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @param aMarkDefaults - the style of a mark, where it names no value
         * @param aTitleBarColorDefault - the color of the active title bar,
         *        where the arguments name none, or <code>null</code> for none;
         *        another title bar ignores it
         * @param aTabGapDefault - the space after the last tab, where the
         *        arguments name none
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments, MarkStyle aMarkDefaults, Integer aTitleBarColorDefault, int aTabGapDefault) {

            String shell = UiArguments.getOptionalString(anArguments, ARGUMENT_SHELL);
            String ref = UiArguments.getOptionalString(anArguments, ARGUMENT_REF);
            UiArguments.checkShellOrRef(shell, ref);
            int maxWidth = ToolArguments.getInt(anArguments, ARGUMENT_MAX_WIDTH, DEFAULT_MAX_WIDTH, MIN_WIDTH);
            boolean returnImage = UiArguments.getBoolean(anArguments, ARGUMENT_RETURN_IMAGE, true);

            File file = null;
            String path = UiArguments.getOptionalString(anArguments, ARGUMENT_FILE);
            if (path != null) {
                file = new File(ToolArguments.toLocalPath(path));
                if (!file.isAbsolute()) {
                    throw new IllegalArgumentException("Argument 'file' must be an absolute path."); //$NON-NLS-1$
                }
                if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) { //$NON-NLS-1$
                    throw new IllegalArgumentException("Argument 'file' must name a PNG file (*.png)."); //$NON-NLS-1$
                }
                try {
                    // Checked now, before the size of the shell is set and the
                    // image is recorded.
                    file.toPath();
                } catch (InvalidPathException e) {
                    throw new IllegalArgumentException("Argument 'file' is no valid path: " + e.getMessage(), e); //$NON-NLS-1$
                }
            }

            boolean hasWidth = isGiven(anArguments, ARGUMENT_WIDTH);
            if (hasWidth != isGiven(anArguments, ARGUMENT_HEIGHT)) {
                throw new IllegalArgumentException("Give 'width' and 'height' together."); //$NON-NLS-1$
            }
            if (file != null && !hasWidth) {
                // The size, with which a dialog opens, may depend on an
                // earlier one.
                throw new IllegalArgumentException(
                    "Give 'width' and 'height' with 'file': the size of the shell, so that the image is the same at every run."); //$NON-NLS-1$
            }
            int width = hasWidth ? size(anArguments, ARGUMENT_WIDTH) : 0;
            int height = hasWidth ? size(anArguments, ARGUMENT_HEIGHT) : 0;

            String titleBarText = UiArguments.getOptionalString(anArguments, ARGUMENT_TITLE_BAR);
            String colorText = UiArguments.getOptionalString(anArguments, ARGUMENT_TITLE_BAR_COLOR);
            if (ref != null && (titleBarText != null || colorText != null)) {
                throw new IllegalArgumentException("Arguments '" + ARGUMENT_TITLE_BAR + "' and '" + ARGUMENT_TITLE_BAR_COLOR //$NON-NLS-1$ //$NON-NLS-2$
                    + "' are for the image of a shell, not of a control ('ref')."); //$NON-NLS-1$
            }
            TitleBar titleBar = ref != null ? TitleBar.NONE : titleBarText == null ? TitleBar.ACTIVE : TitleBar.parse(titleBarText);
            Integer titleBarColor = null;
            if (colorText != null) {
                titleBarColor = MarkStyle.parseHex(colorText);
                if (titleBarColor == null) {
                    throw new IllegalArgumentException("Argument '" + ARGUMENT_TITLE_BAR_COLOR + "' must be a color #RRGGBB, e.g. #FFFFFF."); //$NON-NLS-1$ //$NON-NLS-2$
                }
                if (titleBar != TitleBar.ACTIVE) {
                    throw new IllegalArgumentException("Argument '" + ARGUMENT_TITLE_BAR_COLOR + "' needs '" + ARGUMENT_TITLE_BAR + "': 'active'."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                }
            } else if (titleBar == TitleBar.ACTIVE) {
                titleBarColor = aTitleBarColorDefault;
            }

            int tabGap = aTabGapDefault;
            if (isGiven(anArguments, ARGUMENT_TAB_GAP)) {
                if (ref != null || file == null) {
                    throw new IllegalArgumentException("Argument '" + ARGUMENT_TAB_GAP //$NON-NLS-1$
                        + "' is for the image of a shell for the documentation, with 'file' and without 'ref'."); //$NON-NLS-1$
                }
                tabGap = tabGap(anArguments, ARGUMENT_TAB_GAP);
            }

            return new Request(shell, ref, maxWidth, returnImage, file, width, height, titleBar, titleBarColor,
                marks(anArguments.get(ARGUMENT_MARK), aMarkDefaults), tabGap);
        }

        private static List<Mark> marks(JsonElement aMarks, MarkStyle aMarkDefaults) {

            if (aMarks == null || aMarks.isJsonNull()) {
                return Collections.emptyList();
            }
            if (!aMarks.isJsonArray()) {
                throw new IllegalArgumentException(MARKS_INVALID);
            }
            List<Mark> marks = new ArrayList<>();
            for (JsonElement element : aMarks.getAsJsonArray()) {
                if (!element.isJsonObject()) {
                    throw new IllegalArgumentException(MARKS_INVALID);
                }
                JsonObject mark = element.getAsJsonObject();
                JsonElement markRef = mark.get(ARGUMENT_REF);
                if (markRef == null || !markRef.isJsonPrimitive() || !markRef.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException(MARKS_INVALID);
                }
                String text = markRef.getAsString().trim();
                if (!ReplayStep.isReference(text)) {
                    throw new IllegalArgumentException(
                        "A mark names its widget by a reference of the latest snapshot, e.g. w17, not '" + text + "'."); //$NON-NLS-1$ //$NON-NLS-2$
                }
                marks.add(new Mark(text, MarkArea.Area.fromJson(mark.get(ARGUMENT_AREA)), MarkStyle.fromJson(mark).orElse(aMarkDefaults)));
            }

            return Collections.unmodifiableList(marks);
        }

        private static boolean isGiven(JsonObject anArguments, String aName) {
            JsonElement element = anArguments.get(aName);
            return element != null && !element.isJsonNull();
        }

        private static int size(JsonObject anArguments, String aName) {
            int size = ToolArguments.getInt(anArguments, aName, 0, MIN_SIZE);
            if (size > MAX_SIZE) {
                throw new IllegalArgumentException("Argument '" + aName + "' must be at most " + MAX_SIZE + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            return size;
        }

        String getShell() {
            return shell;
        }

        String getRef() {
            return ref;
        }

        int getMaxWidth() {
            return maxWidth;
        }

        boolean isReturnImage() {
            return returnImage;
        }

        /**
         * Returns the file for an image in full size.
         *
         * @return file or <code>null</code>
         */
        File getFile() {
            return file;
        }

        /**
         * Returns the width of the shell before the image.
         *
         * @return width or 0, if the size stays
         */
        int getWidth() {
            return width;
        }

        int getHeight() {
            return height;
        }

        /**
         * Returns the title bar of the image of a shell.
         *
         * @return title bar; {@link TitleBar#NONE} for a control
         */
        TitleBar getTitleBar() {
            return titleBar;
        }

        /**
         * Returns the color of the active title bar.
         *
         * @return color as RGB or <code>null</code> for none: Windows draws the
         *         active title bar without its tint
         */
        Integer getTitleBarColor() {
            return titleBarColor;
        }

        /**
         * Returns the marks.
         *
         * @return marks, empty without
         */
        List<Mark> getMarks() {
            return marks;
        }

        /**
         * Returns the space after the last tab, that the hints of an image for
         * the documentation check.
         *
         * @return pixels
         */
        int getTabGap() {
            return tabGap;
        }
    }
}
