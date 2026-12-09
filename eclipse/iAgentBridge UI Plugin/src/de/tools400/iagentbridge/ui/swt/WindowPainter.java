/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;

import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.WindowImage;

/**
 * Draws a whole window with its title bar, menu bar and frame by the function
 * PrintWindow of Windows with PW_RENDERFULLCONTENT, as the window manager draws
 * it: also when the window is covered, and without activating it (check K1 of
 * phase 6). The functions of Windows are called by reflection through the
 * internal class OS of SWT, like ForegroundGuard does; without them, e.g. on
 * another platform, the image of a window is not available.
 * <p>
 * A window in the background has an inactive title bar, but it may also be
 * active. Before the image {@link #drawTitleBar} lets Windows draw it active or
 * inactive, as asked (WM_NCACTIVATE), without changing the active window, and
 * for an active one switches off the backdrop effect of Windows 11, which tints
 * an active title bar by the wallpaper and the place of the window. The
 * function for that, DwmSetWindowAttribute, is missing in the SWT of RDi 9.6.
 * The keyboard cues - the underlines of the mnemonics and the focus rectangles
 * - are hidden for every image: Windows shows them, when the last input was a
 * key, also in another window, so that the same image would differ (pilot of
 * phase 6). An image for the documentation is taken without the keyboard focus:
 * the UI thread of the test instance has a focus of its own also behind the
 * window of another program, and a field with the focus shows its selected text
 * blue; when Windows took the activation away, it shows it without. An image
 * for the AI keeps the focus, because the AI tests with it, and taking it away
 * would change the state of the test without a step in the journal (review 1.1
 * of the images without focus). Used in the UI thread only.
 */
public final class WindowPainter {

    private static final String OS_CLASS = "org.eclipse.swt.internal.win32.OS"; //$NON-NLS-1$
    private static final String RECT_CLASS = "org.eclipse.swt.internal.win32.RECT"; //$NON-NLS-1$

    private static final int PW_RENDERFULLCONTENT = 2;
    private static final int WM_NCACTIVATE = 0x0086;
    private static final int WM_UPDATEUISTATE = 0x0128;
    private static final int WM_QUERYUISTATE = 0x0129;
    private static final int UIS_SET = 1;
    private static final int UIS_CLEAR = 2;
    /** UISF_HIDEFOCUS | UISF_HIDEACCEL: the keyboard cues */
    private static final int UISF_HIDE_CUES = 0x1 | 0x2;
    /**
     * RDW_INVALIDATE | RDW_ERASE | RDW_ALLCHILDREN | RDW_UPDATENOW | RDW_FRAME
     */
    private static final int RDW_ALL_NOW = 0x0001 | 0x0004 | 0x0080 | 0x0100 | 0x0400;
    private static final int DWMWA_CAPTION_COLOR = 35;
    private static final int DWMWA_SYSTEMBACKDROP_TYPE = 38;
    private static final int DWMSBT_AUTO = 0;
    private static final int DWMSBT_NONE = 1;
    /** DWMWA_COLOR_DEFAULT: the color of the system */
    private static final int DWMWA_COLOR_DEFAULT = 0xFFFFFFFF;
    /** The size of the value of a window attribute (cbAttribute): a DWORD */
    private static final int SIZE_OF_DWORD = 4;
    private static final int SM_CXSIZEFRAME = 32;
    private static final int SM_CXPADDEDBORDER = 92;

    /** Radius of the round corners of a window of Windows 11 */
    private static final int CORNER_RADIUS = 8;

    /**
     * Color of the visible border of a window of Windows 11, as in the images
     * of the help, that were taken from the screen (167 to 176)
     */
    private static final int BORDER_COLOR = 0xAAAAAA;

    private WindowPainter() {
    }

    /**
     * Returns whether the image of a window with its title bar can be drawn: on
     * Windows with the functions in the SWT of this RDi.
     *
     * @return <code>true</code>, if PrintWindow is there
     */
    public static boolean isAvailable() {
        try {
            os().getMethod("PrintWindow", long.class, long.class, int.class); //$NON-NLS-1$
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /**
     * Returns whether the backdrop effect of a window or the color of its title
     * bar can be set: the SWT of RDi 9.8 and 9.9 has the function, the one of
     * RDi 9.6 has not.
     *
     * @return <code>true</code>, if DwmSetWindowAttribute is there
     */
    public static boolean canFixTitleBar() {
        try {
            os().getMethod("DwmSetWindowAttribute", long.class, int.class, int[].class, int.class); //$NON-NLS-1$
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /**
     * Lets Windows draw the title bar of a shell active or inactive, as the
     * image needs it, without activating or deactivating the window, until
     * {@link Activation#undo()}: the window of a test instance in the
     * background is inactive, but it may be active, e.g. after its start (check
     * K1b of phase 6). The message goes also, if the window has the state
     * already, so that every image is taken on the same way. The keyboard cues
     * are hidden, and for an image for the documentation the focus is taken
     * away like {@link #hideKeyboardCues} does it.
     *
     * @param aShell - the shell
     * @param anActive - <code>true</code>: active, <code>false</code>: inactive
     * @param aFixed - <code>true</code>: an active title bar without the tint
     *        of Windows 11, with the color of the system or the given one;
     *        needs {@link #canFixTitleBar()}
     * @param aColor - the color of the title bar as RGB, or <code>null</code>
     *        for the color of the system
     * @param aTakeFocus - <code>true</code>: take the keyboard focus away, for
     *        an image for the documentation
     * @return the change, that restores the title bar
     * @throws IllegalStateException if the functions of Windows are missing or
     *         fail, also if a listener of the focus throws an exception
     */
    public static Activation drawTitleBar(Shell aShell, boolean anActive, boolean aFixed, Integer aColor, boolean aTakeFocus) {

        long hwnd = handle(aShell);
        // First: if a listener of the field, that loses the focus, throws an
        // exception, nothing else has changed yet (review 1.2 of the images
        // without focus).
        TakenFocus focus = aTakeFocus ? TakenFocus.take() : TakenFocus.NONE;
        int attribute = 0;
        if (anActive && aFixed) {
            attribute = aColor == null ? DWMWA_SYSTEMBACKDROP_TYPE : DWMWA_CAPTION_COLOR;
            setAttribute(hwnd, attribute, aColor == null ? DWMSBT_NONE : colorRef(aColor.intValue()));
        }
        boolean active = foreground() == hwnd;
        ncActivate(hwnd, anActive);
        long cues = hideCuesOf(hwnd);

        return new Activation(hwnd, attribute, active, anActive, focus, cues);
    }

    /**
     * Hides the keyboard cues of the window of a shell for an image without
     * title bar, until {@link Activation#undo()}, and for an image for the
     * documentation takes the keyboard focus away first. The controls draw such
     * an image themselves, also the underlines of the mnemonics and a selected
     * text, that a field with the focus shows blue. The focus goes, whether the
     * test instance is in the foreground or not, without changing the active
     * window: then the image is the same in both cases.
     *
     * @param aShell - the shell of the control of the image
     * @param aTakeFocus - <code>true</code>: take the keyboard focus away, for
     *        an image for the documentation
     * @return the change, that shows the cues again and gives the focus back,
     *         or <code>null</code> without the functions of Windows, e.g. on
     *         another platform
     * @throws IllegalStateException if a listener of the focus throws an
     *         exception
     */
    public static Activation hideKeyboardCues(Shell aShell, boolean aTakeFocus) {
        try {
            os().getMethod("SendMessage", long.class, int.class, long.class, long.class); //$NON-NLS-1$
            os().getMethod("SetFocus", long.class); //$NON-NLS-1$
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }

        long hwnd = handle(aShell);
        TakenFocus focus = aTakeFocus ? TakenFocus.take() : TakenFocus.NONE;
        return new Activation(hwnd, 0, false, false, focus, hideCuesOf(hwnd));
    }

    /**
     * Returns whether the focus, that an image took, goes back: only if no
     * window has got the focus since then, e.g. by a click of the developer,
     * and if the active window of the UI thread is still the same. Otherwise
     * SetFocus would activate the window of the focus again, or the window is
     * closed.
     *
     * @param aTaken - the window, that had the focus before the image, 0 for
     *        none
     * @param aFocusNow - the window with the focus now, 0 for none
     * @param anActiveBefore - the active window of the UI thread before the
     *        image
     * @param anActiveNow - the active window of the UI thread now
     * @return <code>true</code>, if SetFocus gives the focus back
     */
    static boolean givesFocusBack(long aTaken, long aFocusNow, long anActiveBefore, long anActiveNow) {
        return aTaken != 0 && aFocusNow == 0 && anActiveBefore == anActiveNow;
    }

    /**
     * Hides the keyboard cues of a window and its children (WM_UPDATEUISTATE).
     *
     * @return the wParam, that shows them again, 0 for none
     */
    private static long hideCuesOf(long aHwnd) {
        int state = ((Number)sendMessage(aHwnd, WM_QUERYUISTATE, 0)).intValue();
        sendMessage(aHwnd, WM_UPDATEUISTATE, hideCues());
        return restoreCues(state);
    }

    /**
     * Returns the wParam of WM_UPDATEUISTATE, that hides the keyboard cues.
     */
    static long hideCues() {
        return (long)UISF_HIDE_CUES << 16 | UIS_SET;
    }

    /**
     * Returns the wParam of WM_UPDATEUISTATE, that shows the keyboard cues
     * again, which were shown before the image.
     *
     * @param aState - the state of WM_QUERYUISTATE before the image
     * @return wParam, 0 if both were hidden
     */
    static long restoreCues(int aState) {
        int shown = UISF_HIDE_CUES & ~aState;
        return shown == 0 ? 0 : (long)shown << 16 | UIS_CLEAR;
    }

    /**
     * Lets the window and all its children draw themselves again, now: then
     * PrintWindow gets every image after the same drawing, also when the window
     * was not yet drawn after a change of its size (check K1b of phase 6).
     *
     * @param aShell - the shell
     * @throws IllegalStateException if the function of Windows is missing or
     *         fails
     */
    public static void redraw(Shell aShell) {
        try {
            Class<?> rectClass = Class.forName(RECT_CLASS);
            invoke("RedrawWindow", new Class<?>[] { long.class, rectClass, long.class, int.class }, Long.valueOf(handle(aShell)), null, //$NON-NLS-1$
                Long.valueOf(0), Integer.valueOf(RDW_ALL_NOW));
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e.toString(), e);
        }
    }

    /**
     * Lets Windows draw the title bar active or inactive (WM_NCACTIVATE),
     * without changing the active window.
     */
    private static void ncActivate(long aHwnd, boolean anActive) {
        sendMessage(aHwnd, WM_NCACTIVATE, anActive ? 1 : 0);
    }

    private static Object sendMessage(long aHwnd, int aMessage, long aWParam) {
        return invoke("SendMessage", new Class<?>[] { long.class, int.class, long.class, long.class }, Long.valueOf(aHwnd), //$NON-NLS-1$
            Integer.valueOf(aMessage), Long.valueOf(aWParam), Long.valueOf(0));
    }

    /**
     * Draws the whole window of a shell. The invisible borders are cut off, the
     * visible border of Windows 11 goes around it, and the outside of the round
     * corners becomes transparent. The content is compared with the image, that
     * the controls draw themselves: if they differ too much, e.g. a white
     * image, there is no image. The texts of the labels are taken from that
     * image: Windows draws them in an active window a little differently (check
     * K1b of phase 6).
     *
     * @param aShell - the shell, not minimized
     * @return the image and the reason, why there is none
     * @throws IllegalStateException if the functions of Windows are missing or
     *         fail
     */
    public static Painted paint(Shell aShell) {

        long hwnd = handle(aShell);
        Rectangle window = windowRect(hwnd);
        if (window.width <= 0 || window.height <= 0) {
            return Painted.none("the window has no size"); //$NON-NLS-1$
        }

        ImageData printed;
        Image image = new Image(aShell.getDisplay(), window.width, window.height);
        try {
            GC gc = new GC(image);
            try {
                long hdc = ((Number)field(GC.class, "handle").get(gc)).longValue(); //$NON-NLS-1$
                Object done = invoke("PrintWindow", new Class<?>[] { long.class, long.class, int.class }, Long.valueOf(hwnd), Long.valueOf(hdc), //$NON-NLS-1$
                    Integer.valueOf(PW_RENDERFULLCONTENT));
                if (!Boolean.TRUE.equals(done)) {
                    return Painted.none("PrintWindow failed"); //$NON-NLS-1$
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e.toString(), e);
            } finally {
                gc.dispose();
            }
            printed = image.getImageData();
        } finally {
            image.dispose();
        }

        // Compare in the areas of the children with the image, that they draw
        // themselves.
        Rectangle client = aShell.getClientArea();
        Point clientOnScreen = aShell.toDisplay(client.x, client.y);
        ImageData content = ShellPainter.paint(aShell);
        List<PixelRect> children = new ArrayList<>();
        for (Control child : aShell.getChildren()) {
            if (child.isVisible()) {
                Rectangle bounds = child.getBounds();
                children.add(new PixelRect(bounds.x - client.x, bounds.y - client.y, bounds.width, bounds.height));
            }
        }
        int offsetX = clientOnScreen.x - window.x;
        int offsetY = clientOnScreen.y - window.y;
        int[] contentRgb = ImagePixels.toRgb(content);
        String differs = WindowImage.compare(ImagePixels.toRgb(printed), printed.width, offsetX, offsetY, contentRgb, content.width, children);
        if (differs != null) {
            return Painted.none(differs);
        }

        // The texts of the labels as Control.print draws them, whether the
        // window is active or not.
        List<PixelRect> labels = new ArrayList<>();
        addLabels(aShell, new Rectangle(clientOnScreen.x, clientOnScreen.y, client.width, client.height), clientOnScreen, labels);
        WindowImage whole = WindowImage.of(ImagePixels.toArgb(printed), printed.width, printed.height).takeFromContent(contentRgb, content.width,
            offsetX, offsetY, labels);

        int border = metric(SM_CXSIZEFRAME) + metric(SM_CXPADDEDBORDER);
        // Below the title bar and the menu bar the borders are black.
        WindowImage cropped = whole.cropBorders(border, offsetY);
        WindowImage framed = cropped.withBorder(BORDER_COLOR, CORNER_RADIUS);

        return Painted.of(ImagePixels.fromArgb(framed.getPixels(), framed.getWidth(), framed.getHeight()),
            new Point(window.x + framed.getLeft(), window.y), framed.getInside());
    }

    /**
     * Adds the visible areas of the visible labels below a composite, in the
     * coordinates of the client area of the shell: clipped by the client areas
     * of their parents, e.g. of a scrolled composite.
     *
     * @param aComposite - the composite
     * @param aVisible - the visible area of its client area on the screen
     * @param aClientOnScreen - the top left corner of the client area of the
     *        shell on the screen
     * @param aLabels - gets the areas
     */
    private static void addLabels(Composite aComposite, Rectangle aVisible, Point aClientOnScreen, List<PixelRect> aLabels) {

        Display display = aComposite.getDisplay();
        for (Control child : aComposite.getChildren()) {
            if (!child.isVisible()) {
                continue;
            }
            Rectangle visible = display.map(aComposite, null, child.getBounds()).intersection(aVisible);
            if (visible.isEmpty()) {
                continue;
            }
            if (child instanceof Label) {
                aLabels.add(new PixelRect(visible.x - aClientOnScreen.x, visible.y - aClientOnScreen.y, visible.width, visible.height));
            } else if (child instanceof Composite) {
                Composite composite = (Composite)child;
                Rectangle clientOnScreen = display.map(composite, null, composite.getClientArea());
                addLabels(composite, clientOnScreen.intersection(visible), aClientOnScreen, aLabels);
            }
        }
    }

    private static void setAttribute(long aHwnd, int anAttribute, int aValue) {
        // SWT returns the HRESULT S_OK (0) as false.
        invoke("DwmSetWindowAttribute", new Class<?>[] { long.class, int.class, int[].class, int.class }, Long.valueOf(aHwnd), //$NON-NLS-1$
            Integer.valueOf(anAttribute), new int[] { aValue }, Integer.valueOf(SIZE_OF_DWORD));
    }

    /**
     * Returns a color as COLORREF of Windows: 0x00BBGGRR.
     */
    static int colorRef(int anRgb) {
        return (anRgb & 0xFF) << 16 | anRgb & 0xFF00 | anRgb >> 16 & 0xFF;
    }

    private static Rectangle windowRect(long aHwnd) {
        try {
            Class<?> rectClass = Class.forName(RECT_CLASS);
            Object rect = rectClass.getConstructor().newInstance();
            invoke("GetWindowRect", new Class<?>[] { long.class, rectClass }, Long.valueOf(aHwnd), rect); //$NON-NLS-1$
            int left = rectClass.getField("left").getInt(rect); //$NON-NLS-1$
            int top = rectClass.getField("top").getInt(rect); //$NON-NLS-1$
            return new Rectangle(left, top, rectClass.getField("right").getInt(rect) - left, rectClass.getField("bottom").getInt(rect) - top); //$NON-NLS-1$ //$NON-NLS-2$
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e.toString(), e);
        }
    }

    private static int metric(int anIndex) {
        return ((Number)invoke("GetSystemMetrics", new Class<?>[] { int.class }, Integer.valueOf(anIndex))).intValue(); //$NON-NLS-1$
    }

    private static long foreground() {
        return ((Number)invoke("GetForegroundWindow", new Class<?>[0])).longValue(); //$NON-NLS-1$
    }

    private static long handle(Control aControl) {
        try {
            return ((Number)field(Control.class, "handle").get(aControl)).longValue(); //$NON-NLS-1$
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e.toString(), e);
        }
    }

    private static Field field(Class<?> aClass, String aName) {
        try {
            return aClass.getField(aName);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e.toString(), e);
        }
    }

    private static Class<?> os() throws ClassNotFoundException {
        return Class.forName(OS_CLASS);
    }

    private static Object invoke(String aName, Class<?>[] aTypes, Object... anArguments) {
        try {
            Method method = os().getMethod(aName, aTypes);
            return method.invoke(null, anArguments);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(aName + " failed: " + e.getCause(), e.getCause()); //$NON-NLS-1$
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IllegalStateException(aName + " is not available: " + e, e); //$NON-NLS-1$
        }
    }

    private static long setFocus(long aHwnd) {
        return ((Number)invoke("SetFocus", new Class<?>[] { long.class }, Long.valueOf(aHwnd))).longValue(); //$NON-NLS-1$
    }

    private static long focusWindow() {
        return ((Number)invoke("GetFocus", new Class<?>[0])).longValue(); //$NON-NLS-1$
    }

    private static long activeWindow() {
        return ((Number)invoke("GetActiveWindow", new Class<?>[0])).longValue(); //$NON-NLS-1$
    }

    /**
     * The keyboard focus of the UI thread, that an image took away
     * (SetFocus(NULL)): the window, that had it, and the active window of the
     * thread then. The window keeps being the active one, the foreground does
     * not change, and the controls draw themselves without the focus: without
     * the blue of a selected text, the cursor and the focus line of a field,
     * the selected item of a tree gray. The control, that loses the focus, gets
     * FocusOut, e.g. a filter field shows its message instead of the selected
     * initial text; a dropped down list of a combo closes. An image for the AI
     * takes none, see the class.
     */
    private static final class TakenFocus {

        private static final TakenFocus NONE = new TakenFocus(0, 0);

        private final long window;
        private final long active;

        private TakenFocus(long aWindow, long anActive) {
            window = aWindow;
            active = anActive;
        }

        /**
         * Takes the focus of the UI thread away.
         *
         * @return the taken focus, NONE, if no window had it
         */
        static TakenFocus take() {
            long activeBefore = activeWindow();
            long taken = setFocus(0);
            return taken == 0 ? NONE : new TakenFocus(taken, activeBefore);
        }

        /**
         * Gives the focus back to the window, that had it, see
         * {@link WindowPainter#givesFocusBack}.
         */
        void giveBack() {
            if (window != 0 && givesFocusBack(window, focusWindow(), active, activeWindow())) {
                setFocus(window);
            }
        }
    }

    /**
     * What {@link WindowPainter#drawTitleBar} changed for an image: the title
     * bar, that Windows draws active or inactive, the effect or the color of an
     * active one, the hidden keyboard cues and the focus, that it took away for
     * an image for the documentation; {@link WindowPainter#hideKeyboardCues}
     * the cues and the focus only. {@link #undo()} restores them.
     */
    public static final class Activation {

        private final long hwnd;
        private final int attribute;
        private final boolean wasActive;
        private final boolean drawnActive;
        private final TakenFocus focus;
        /** wParam of WM_UPDATEUISTATE, that shows the cues again, or 0 */
        private final long cues;
        /**
         * undo() works once: it may be called after the image and at a failure
         */
        private final AtomicBoolean undone = new AtomicBoolean();

        private Activation(long aHwnd, int anAttribute, boolean aWasActive, boolean aDrawnActive, TakenFocus aFocus, long aCues) {
            hwnd = aHwnd;
            attribute = anAttribute;
            wasActive = aWasActive;
            drawnActive = aDrawnActive;
            focus = aFocus;
            cues = aCues;
        }

        /**
         * Lets Windows draw the title bar as before: as active or inactive, as
         * the window is, and with the effect and the color of the system; shows
         * the keyboard cues again, that were shown, and gives the focus back,
         * last, because a listener of the focus may throw an exception (review
         * 1.2 of the images without focus). A filter field, that showed its
         * selected initial text, shows its message also afterwards: its
         * FocusOut changed the text.
         */
        public void undo() {
            if (!undone.compareAndSet(false, true)) {
                return;
            }
            if (cues != 0) {
                sendMessage(hwnd, WM_UPDATEUISTATE, cues);
            }
            if (wasActive != drawnActive) {
                ncActivate(hwnd, wasActive);
            }
            if (attribute == DWMWA_SYSTEMBACKDROP_TYPE) {
                setAttribute(hwnd, attribute, DWMSBT_AUTO);
            } else if (attribute == DWMWA_CAPTION_COLOR) {
                setAttribute(hwnd, attribute, DWMWA_COLOR_DEFAULT);
            }
            focus.giveBack();
        }
    }

    /**
     * The image of a window and its left upper corner on the screen, or the
     * reason, why there is none.
     */
    public static final class Painted {

        private final ImageData image;
        private final Point origin;
        private final PixelRect inside;
        private final String reason;

        private Painted(ImageData anImage, Point anOrigin, PixelRect anInside, String aReason) {
            image = anImage;
            origin = anOrigin;
            inside = anInside;
            reason = aReason;
        }

        static Painted of(ImageData anImage, Point anOrigin, PixelRect anInside) {
            return new Painted(anImage, anOrigin, anInside, null);
        }

        static Painted none(String aReason) {
            return new Painted(null, null, null, aReason);
        }

        /**
         * Returns the image.
         *
         * @return image or <code>null</code>
         */
        public ImageData getImage() {
            return image;
        }

        /**
         * Returns the left upper corner of the image on the screen.
         *
         * @return point or <code>null</code>
         */
        public Point getOrigin() {
            return origin;
        }

        /**
         * Returns the part of the image inside the border of the window, in
         * which the marks lie.
         *
         * @return area or <code>null</code>
         */
        public PixelRect getInside() {
            return inside;
        }

        /**
         * Returns, why there is no image.
         *
         * @return reason or <code>null</code>
         */
        public String getReason() {
            return reason;
        }
    }
}
