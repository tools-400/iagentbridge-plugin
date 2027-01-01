/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * The names of the tools of the UI plug-in. Every tool returns its name from
 * here, and the journal, the scripts, the replay and the SWTBot code use the
 * same constants, so that the compiler checks every name.
 */
public final class UiToolNames {

    public static final String BUNDLES = "ui_bundles"; //$NON-NLS-1$
    public static final String CHECK = "ui_check"; //$NON-NLS-1$
    public static final String CLICK = "ui_click"; //$NON-NLS-1$
    public static final String CLOSE = "ui_close"; //$NON-NLS-1$
    public static final String COMMAND = "ui_command"; //$NON-NLS-1$
    public static final String DROP = "ui_drop"; //$NON-NLS-1$
    public static final String ERROR_LOG = "ui_error_log"; //$NON-NLS-1$
    public static final String EXPECT = "ui_expect"; //$NON-NLS-1$
    public static final String FILE_DIALOG = "ui_file_dialog"; //$NON-NLS-1$
    public static final String GUIDE = "ui_guide"; //$NON-NLS-1$
    public static final String JOURNAL = "ui_journal"; //$NON-NLS-1$
    public static final String KEY = "ui_key"; //$NON-NLS-1$
    public static final String LPEX = "ui_lpex"; //$NON-NLS-1$
    public static final String MENU = "ui_menu"; //$NON-NLS-1$
    public static final String MESSAGE_BOX = "ui_message_box"; //$NON-NLS-1$
    public static final String REPLAY = "ui_replay"; //$NON-NLS-1$
    public static final String RESIZE = "ui_resize"; //$NON-NLS-1$
    public static final String SCREENSHOT = "ui_screenshot"; //$NON-NLS-1$
    public static final String SELECT = "ui_select"; //$NON-NLS-1$
    public static final String SNAPSHOT = "ui_snapshot"; //$NON-NLS-1$
    public static final String TYPE = "ui_type"; //$NON-NLS-1$
    public static final String WAIT = "ui_wait"; //$NON-NLS-1$

    public static final String CHECK_LAUNCH = "check_launch"; //$NON-NLS-1$
    public static final String LIST_LAUNCHES = "list_launches"; //$NON-NLS-1$
    public static final String START_LAUNCH = "start_launch"; //$NON-NLS-1$
    public static final String STOP_LAUNCH = "stop_launch"; //$NON-NLS-1$

    public static final String BUILD_SITE = "build_site"; //$NON-NLS-1$
    public static final String RUN_ANT = "run_ant"; //$NON-NLS-1$

    private UiToolNames() {
    }
}
