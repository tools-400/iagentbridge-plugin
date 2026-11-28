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
import java.util.Date;
import java.util.Locale;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.SnapshotWriter;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.ShellPainter;
import de.tools400.iagentbridge.ui.swt.ShellPicker;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WidgetModelBuilder;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * Tool 'ui_screenshot': an image of a shell or a control of the test instance,
 * drawn by the controls themselves, so that it is right, also when the window
 * is covered, and the test instance is never brought to the front. With 'file'
 * it writes an image for the documentation in full size and is a step of the
 * journal; 'width' and 'height' set the size of the shell before.
 */
public class UiScreenshotTool extends AbstractUiTool {

    private static final String DESCRIPTION = "Returns a screenshot of a shell or a control of the test instance of RDi as PNG image " //$NON-NLS-1$
        + "and saves it in a file. The controls draw themselves, so the image is right, also when other windows cover the test instance; " //$NON-NLS-1$
        + "the test instance is not brought to the front. The image of a shell has no title bar and no menu bar. With 'file' the image " //$NON-NLS-1$
        + "is also written there in full size, e.g. for the documentation, and the call is a step of the journal, which ui_replay " //$NON-NLS-1$
        + "runs with 'screenshots': true; 'width' and 'height' set the size of the shell before, so that every image has the same size." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final int MIN_SIZE = 100;
    private static final int MAX_SIZE = 10000;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"shell\":{\"type\":\"string\",\"description\":\"Reference or title of a shell. Default: the active shell.\"}," //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of a control, e.g. w17, instead of a shell.\"}," //$NON-NLS-1$
        + "\"maxWidth\":{\"type\":\"integer\",\"description\":\"Wider images are scaled down to this width. Default: 1280.\"}," //$NON-NLS-1$
        + "\"returnImage\":{\"type\":\"boolean\",\"description\":\"Return the image in the result. false saves it only and returns " //$NON-NLS-1$
        + "the path, e.g. for screenshots for the developer, that you need not see; the folder keeps the newest " + ScreenshotFiles.KEEP //$NON-NLS-1$
        + " images. Default: true.\"}," //$NON-NLS-1$
        + "\"file\":{\"type\":\"string\",\"description\":\"Absolute path of a PNG file, to which the image is written in full size, " //$NON-NLS-1$
        + "without 'maxWidth'; an existing file is replaced, missing folders are created.\"}," //$NON-NLS-1$
        + "\"width\":{\"type\":\"integer\",\"minimum\":" + MIN_SIZE + ",\"maximum\":" + MAX_SIZE //$NON-NLS-1$ //$NON-NLS-2$
        + ",\"description\":\"Width of the shell, set before the image, with 'height'. The shell keeps the size.\"}," //$NON-NLS-1$
        + "\"height\":{\"type\":\"integer\",\"minimum\":" + MIN_SIZE + ",\"maximum\":" + MAX_SIZE //$NON-NLS-1$ //$NON-NLS-2$
        + ",\"description\":\"Height of the shell, set before the image, with 'width'.\"}}}"; //$NON-NLS-1$

    private static final String ARGUMENT_RETURN_IMAGE = "returnImage"; //$NON-NLS-1$
    private static final String ARGUMENT_SHELL = "shell"; //$NON-NLS-1$
    private static final String ARGUMENT_REF = "ref"; //$NON-NLS-1$
    private static final String ARGUMENT_MAX_WIDTH = "maxWidth"; //$NON-NLS-1$
    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$
    private static final String ARGUMENT_WIDTH = "width"; //$NON-NLS-1$
    private static final String ARGUMENT_HEIGHT = "height"; //$NON-NLS-1$

    private static final int DEFAULT_MAX_WIDTH = 1280;
    private static final int MIN_WIDTH = 100;
    private static final String MIME_PNG = "image/png"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "ui_screenshot"; //$NON-NLS-1$
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {
        return execute(anArguments, aHint -> {
            // The result names the hint.
        });
    }

    /**
     * Takes the screenshot. A hint, that the screen or the minimum size of the
     * shell limited its size, is the first line of the result after the number
     * of the journal and the failures of earlier actions and goes to the
     * consumer, too, so that ui_replay names it.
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

        Request request = Request.parse(anArguments);
        // An image for the documentation is a step of the journal; the steps
        // of ui_replay are not recorded.
        boolean recorded = request.getFile() != null && !UiArguments.isReplay(anArguments);

        Display display = getDisplay();
        Capture capture;
        try {
            capture = UiThread.read(display, UI_TIMEOUT_SECONDS, () -> capture(display, request, recorded ? anArguments : null));
        } catch (UiThreadBusyException e) {
            return busy(e);
        }
        if (capture.failure != null) {
            return failed(capture);
        }

        String journal = journalLine(capture.entry);
        String written;
        try {
            written = write(request.getFile(), capture.data);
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

        String sizeLimit = ""; //$NON-NLS-1$
        if (capture.sizeLimit != null) {
            aHints.accept(capture.sizeLimit);
            sizeLimit = capture.sizeLimit + "\n"; //$NON-NLS-1$
        }
        String text = journal + takePendingFailures() + sizeLimit + "Screenshot of " + capture.description + ", " + data.width + "x" + data.height //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + " pixels" //$NON-NLS-1$
            + (capture.data.width > maxWidth ? " (scaled down from " + capture.data.width + "x" + capture.data.height + ")" : "") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + ", saved in " + file.getPath() + written; //$NON-NLS-1$

        return result(text, bytes, request.isReturnImage());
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
    private static String write(File aFile, ImageData aData) throws IOException {

        if (aFile == null) {
            return ""; //$NON-NLS-1$
        }

        File parent = aFile.getAbsoluteFile().getParentFile();
        if (parent != null) {
            Files.createDirectories(parent.toPath());
        }
        Files.write(aFile.toPath(), png(aData));

        return ", written in full size (" + aData.width + "x" + aData.height + " pixels) to " + aFile.getPath(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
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
     * for a script.
     *
     * @param anArguments - arguments of the tool
     * @param aRequest - the request read from them
     * @param aWindow - <code>true</code>, if the shell is a window of the
     *        workbench
     * @return the arguments as JSON
     */
    static String journalArguments(JsonObject anArguments, Request aRequest, boolean aWindow) {

        JsonObject arguments = new JsonParser().parse(UiArguments.forJournal(anArguments)).getAsJsonObject();
        JsonElement shell = arguments.get(ARGUMENT_SHELL);
        if (aWindow || shell != null && shell.isJsonPrimitive() && shell.getAsString().trim().matches("w[0-9]+")) { //$NON-NLS-1$
            arguments.remove(ARGUMENT_SHELL);
        }
        if (aRequest.getFile() != null) {
            arguments.addProperty(ARGUMENT_FILE, aRequest.getFile().getPath());
        }
        arguments.remove(ARGUMENT_MAX_WIDTH);
        arguments.remove(ARGUMENT_RETURN_IMAGE);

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
     * Sets the size of the shell, if asked, records the step, if the arguments
     * of the tool are given, and draws the shell or the control in the UI
     * thread. An exception of the drawing after the step was recorded is
     * returned with the entry, so that the result names its number.
     */
    private Capture capture(Display aDisplay, Request aRequest, JsonObject anArguments) {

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

        String sizeLimit = null;
        if (aRequest.getWidth() > 0) {
            Shell shell = control.getShell();
            shell.setSize(aRequest.getWidth(), aRequest.getHeight());
            Point size = shell.getSize();
            sizeLimit = sizeLimit(size.x, size.y, aRequest.getWidth(), aRequest.getHeight());
        }

        JournalEntry entry = anArguments == null ? null : record(control, aRequest, anArguments);

        String description;
        if (control instanceof Shell) {
            description = "shell " + SnapshotWriter.quote(((Shell)control).getText()) + " [" + WidgetRefs.of(control) + "]"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } else {
            description = WidgetModelBuilder.typeName(control) + " [" + WidgetRefs.of(control) + "]"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        try {
            return Capture.painted(ShellPainter.paint(control), description, sizeLimit, entry);
        } catch (RuntimeException | LinkageError e) {
            if (entry == null) {
                throw e;
            }
            return Capture.failed(entry, e);
        }
    }

    /**
     * Records the image in the journal: a control with its locator, a shell by
     * its scope. Runs in the UI thread.
     */
    private JournalEntry record(Control aControl, Request aRequest, JsonObject anArguments) {

        WorkbenchScopeFinder scopes = new WorkbenchScopeFinder();
        if (aRequest.getRef() != null) {
            return ActionTarget.of(aControl).record(getJournal(), scopes, getName(), journalArguments(anArguments, aRequest, false));
        }

        // ui_replay takes the active shell for a step of a window of the
        // workbench, after it has checked, that the window is active.
        Shell shell = (Shell)aControl;
        Scope scope = scopes.scopeOf(shell);
        return getJournal().add(getName(), journalArguments(anArguments, aRequest, scopes.isWindow(shell)),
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
     * The image of a shell or a control with its description and the text, that
     * the size of the shell is limited, or the exception, with which drawing it
     * failed; and its entry of the journal.
     */
    private static final class Capture {

        private final ImageData data;
        private final String description;
        private final String sizeLimit;
        private final JournalEntry entry;
        private final Throwable failure;

        private Capture(ImageData aData, String aDescription, String aSizeLimit, JournalEntry anEntry, Throwable aFailure) {
            data = aData;
            description = aDescription;
            sizeLimit = aSizeLimit;
            entry = anEntry;
            failure = aFailure;
        }

        static Capture painted(ImageData aData, String aDescription, String aSizeLimit, JournalEntry anEntry) {
            return new Capture(aData, aDescription, aSizeLimit, anEntry, null);
        }

        static Capture failed(JournalEntry anEntry, Throwable aFailure) {
            return new Capture(null, null, null, anEntry, aFailure);
        }
    }

    /**
     * The arguments of ui_screenshot.
     */
    static final class Request {

        private final String shell;
        private final String ref;
        private final int maxWidth;
        private final boolean returnImage;
        private final File file;
        private final int width;
        private final int height;

        private Request(String aShell, String aRef, int aMaxWidth, boolean aReturnImage, File aFile, int aWidth, int aHeight) {
            shell = aShell;
            ref = aRef;
            maxWidth = aMaxWidth;
            returnImage = aReturnImage;
            file = aFile;
            width = aWidth;
            height = aHeight;
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments) {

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
            int width = hasWidth ? size(anArguments, ARGUMENT_WIDTH) : 0;
            int height = hasWidth ? size(anArguments, ARGUMENT_HEIGHT) : 0;

            return new Request(shell, ref, maxWidth, returnImage, file, width, height);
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
    }
}
