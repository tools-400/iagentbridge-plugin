# iAgentBridge – Usage

How to connect an MCP client to RDi, how to use the tools and how to set up the server. For what
the plug-in is for, its requirements and how to install it, see [README.md](README.md).

## Quick start

1. Install the plug-in and restart RDi. The view *Error Log* shows the message
   `iAgentBridge server listening on http://127.0.0.1:39096/mcp, token: ...`.
2. Open *Window > Preferences > iAgentBridge* and press *Copy* next to the command for Claude Code.
3. Run the command in a PowerShell of its own, not in a Claude Code session. It registers the
   server in Claude Code for all your projects, under a name like `rdi096` for RDi 9.6, so that
   Claude Code waits up to 15 minutes for a tool, see [Time limits of Claude
   Code](#time-limits-of-claude-code):

   ```powershell
   @{type='http'; url='http://127.0.0.1:39096/mcp'; headers=@{Authorization='Bearer ' + (Get-Content 'C:\Users\<user>\.iagentbridge\token')}; timeout=900000} | ConvertTo-Json -Compress | claude mcp add-json --scope user rdi096 -
   ```

4. Start a new Claude Code session. The tools are named `mcp__rdi096__clean_up`,
   `mcp__rdi096__get_problems`, `mcp__rdi096__import_projects`, `mcp__rdi096__run_tests` and
   `mcp__rdi096__workspace_info`, with the optional feature *iAgentBridge UI* also the
   [UI tools](#ui-tools), e.g. `mcp__rdi096__ui_snapshot` and `mcp__rdi096__ui_click`. Check the
   connection with `claude mcp get rdi096`.

The name is the name of the entry in the configuration of Claude Code (`~/.claude.json` with
`--scope user`); the plug-in only suggests it. Remove the entry with
`claude mcp remove rdi096 -s user`.

### Time limits of Claude Code

Claude Code ends the call of a tool after 60 seconds, unless the entry of the server has the field
`timeout` in milliseconds; then it waits that long. `get_problems` with `build: full`, `run_tests`,
`start_launch`, `stop_launch`, `ui_wait` and `ui_replay` can take longer. The command of the quick
start sets `"timeout": 900000`, 15 minutes. An entry, that `claude mcp add` made, has no
`timeout`: remove it and run the command of the quick start. PowerShell builds the JSON of the
entry and passes it on stdin, so that no quotes get lost on the command line; Claude Code does not
read the JSON from stdin inside a Claude Code session. When Claude Code ends a call, the tool still
runs to its end in RDi, and the server answers no other call meanwhile.

## Tools

### clean_up

Runs *Source > Clean Up* of RDi on Java files and saves them, like the menu with the configured
profiles. The clean-up profile is the one of the project settings, if the project has its own
settings, otherwise the one of the workspace. The formatter is part of Clean Up, if the profile
enables it.

Argument:

| Name | Content |
|---|---|
| `files` | absolute paths of the `.java` files, e.g. `C:/workspaces/project/src/a/B.java` or `/c/workspaces/project/src/a/B.java` (Git Bash) |

Result, for each file: the project, the clean-up profile and whether Clean Up changed the file,
or the reason why it was skipped:

| Message | Reason |
|---|---|
| `File not found.` | the path does not exist |
| `The file does not belong to an open project of the RDi workspace ...` | the file is outside of the projects of the workspace, e.g. in a Git worktree or in a closed project |
| `The file is not a Java source file on the build path of project ...` | the file is not in a source folder of a Java project |
| `The file has unsaved changes in an RDi editor.` | save or discard the changes in RDi first |

The tool reads the files from disk before Clean Up, so changes made outside of RDi are taken into
account. Messages of the condition checks of Clean Up, e.g. about compile errors, are returned in
`messages`.

### get_problems

Returns the errors and warnings, that RDi shows in the view *Problems*: compile errors and
warnings of Java files, errors of the build path and the errors of the plug-in development tools,
e.g. in `MANIFEST.MF`, `plugin.xml` and `build.properties`. An agent calls it after it changed
files outside of RDi, to check that the code compiles.

Before it reads the problems, the tool reads the projects and the projects, that they depend on,
from disk and builds them. Then it waits for the automatic build of RDi, so that no problems are
missing. Reading and building run as jobs *iAgentBridge: Refreshing projects* and *iAgentBridge:
Building projects*, which the view *Progress* shows and in which you can cancel them.

Arguments, all optional:

| Name | Default | Content |
|---|---|---|
| `projects` | all open projects | names of projects of the RDi workspace |
| `files` | – | absolute paths of files, like the files of `clean_up`; the tool builds their projects and returns only the problems of these files and of their projects, e.g. an error of the build path. Errors, that a change causes in other files, e.g. in the callers of a changed method, are returned only with `projects`. Not together with `projects`. |
| `build` | `incremental` | `incremental` reads the projects from disk and builds the changes, `full` rebuilds the projects completely, `none` returns the problems, that RDi shows now, without reading from disk and without a build |
| `minSeverity` | `warning` | lowest severity returned: `error`, `warning` or `info` |
| `maxProblems` | `200` | maximum number of problems returned |

Result:

```json
{
  "build": "incremental",
  "counts": { "error": 1, "warning": 3 },
  "truncated": false,
  "problems": [
    { "severity": "error", "file": "C:/ws/p/src/a/B.java", "project": "p", "line": 42,
      "message": "The method foo() is undefined for the type B",
      "type": "org.eclipse.jdt.core.problem", "id": 67108964 }
  ],
  "warnings": [ "C:/ws/p/src/a/C.java has unsaved changes in an RDi editor. Its problems are those of the file on disk." ]
}
```

* `counts`: the number of problems per severity, from `error` down to `minSeverity`, also of the
  problems, that `maxProblems` cuts off.
* `truncated`: `true`, if there are more problems than `maxProblems`.
* `problems`: sorted by severity, file and line. `file` is the absolute path of the file, or of the
  folder or project, e.g. for an error of the build path. `line` is missing, if the problem has no
  line. `type` is the type of the marker, e.g. `org.eclipse.jdt.core.problem` of the Java compiler
  or `org.eclipse.pde.core.problem` of the plug-in development tools. `id` is the ID of a problem
  of the Java compiler.
* `warnings`: files with unsaved changes in an RDi editor. Their problems are those of the file on
  disk, not of the text in the editor. Also errors of reading from disk or of the build, e.g. of a
  builder of a project, with the messages of RDi: `The build failed, the problems may be
  incomplete: ...`. RDi goes on with the other builders and projects, so the tool returns the
  problems all the same. RDi shows no dialog for such an error; the view *Progress* keeps it, and
  an error of a builder is also in the *Error Log*.

The tool fails with one of these messages:

| Message | Reason |
|---|---|
| `Project '...' is not an open project of the RDi workspace ...` | the project does not exist or is closed |
| `<path>: File not found.` | the path does not exist |
| `<path>: The file does not belong to an open project of the RDi workspace ...` | the file is outside of the projects of the workspace, e.g. in a Git worktree or in a closed project |
| `Pass either 'projects' or 'files', not both.` | both arguments are set |
| `Argument '...' must be ...` | an argument has a wrong type or value |
| `The refresh or the build was cancelled in RDi.` | the job was cancelled in the view *Progress* |

### import_projects

Imports existing projects into the RDi workspace, like *File > Import... > General > Existing
Projects into Workspace* without *Copy projects into workspace*: the projects stay, where they are,
e.g. in a Git working copy. An agent calls it, when a project, that it wants to build or test with
the other tools, is not in the workspace yet. The tool runs as job *iAgentBridge: Importing
projects*, which the view *Progress* shows and in which you can cancel it.

Argument:

| Name | Content |
|---|---|
| `paths` | absolute paths of directories: the directory of a project, which contains the file `.project`, or a directory, below which the tool searches projects, e.g. the working copy of a repository |

The tool searches like the wizard with *Search for nested projects* turned off: it does not search
the directories of the projects, that it finds, and it skips the directories `.metadata` and `.git`.
A project gets the name of its file `.project` and is opened. Afterwards RDi builds it, if
*Project > Build Automatically* is on; `get_problems` builds it and returns its problems.

Result, for each project:

```json
{
  "counts": { "imported": 1, "existing": 1, "failed": 1 },
  "projects": [
    { "result": "imported", "project": "my.lib", "location": "C:/git/repo/my.lib" },
    { "result": "existing", "project": "my.app", "location": "C:/git/repo/my.app" },
    { "result": "failed", "project": "my.test", "location": "C:/git/repo/my.test",
      "message": "A project of that name is already in the RDi workspace at C:/git/old/my.test." }
  ]
}
```

* `imported`: the project is new in the workspace.
* `existing`: the directory is already a project of the workspace, maybe with another name;
  `message` says, if it is closed.
* `failed`: `message` tells why, see the table below. `project` is missing, if the tool found no
  project.

The tool fails with the same JSON, if a project could not be imported, with `"cancelled": true`,
if the import was cancelled in the view *Progress*, and with `error`, if the import ended with an
error of RDi; the projects listed have been handled before.

| Message | Reason |
|---|---|
| `The path is not absolute.` | e.g. `.` |
| `Directory not found.` | the path does not exist |
| `Not a directory.` | the path is a file, e.g. the file `.project` |
| `No project found: ...` | neither the directory nor a directory below it contains a file `.project` |
| `A project of that name is already in the RDi workspace at ...` | another directory is imported under the same name |
| messages of RDi | e.g. the file `.project` cannot be read, or the directory is directly in the directory of the workspace, but has another name than the project |

### run_tests

Runs a launch configuration of the type *JUnit* or *JUnit Plug-in Test*, like *Run* in RDi, waits
for the end of the tests and returns their results. The view *JUnit* of RDi shows the test run as
usual. The tool runs as job *iAgentBridge: Running the tests of* with the name of the launch
configuration, which the view *Progress* shows and in which you can cancel it.

The tool does not build: call `get_problems` first, which reads the changed files from disk and
builds them. The tool does not start the tests, if the project of the launch configuration or a
project, that it references, has compile errors or files with unsaved changes in an RDi editor,
because RDi would ask in a dialog first. For a *JUnit Plug-in Test* RDi also checks the other
plug-ins of the workspace, that the test launches; their compile errors still open the dialog, which
must be answered in RDi.

Arguments:

| Name | Default | Content |
|---|---|---|
| `launch` | – | name of the launch configuration, as RDi shows it in *Run > Run Configurations...* |
| `timeoutSeconds` | `600` | maximum duration of the test run, including the start of the test VM, but not a dialog of RDi before the launch; then the tool ends the test run |
| `maxFailures` | `20` | maximum number of failed tests and of ignored tests with a reason, that are returned |

Result:

```json
{
  "launch": "my tests",
  "result": "failed",
  "counts": { "run": 3, "failures": 1, "errors": 1, "ignored": 1 },
  "seconds": 1.0,
  "truncated": false,
  "failures": [
    { "result": "error", "class": "a.BTest", "method": "testFoo",
      "trace": "java.lang.NullPointerException\n\tat a.BTest.testFoo(BTest.java:18)" },
    { "result": "failure", "class": "a.BTest", "method": "testBar",
      "expected": "expected text", "actual": "actual text",
      "trace": "org.junit.ComparisonFailure: expected:<[expected] text> but was:<[actual] text>\n\tat a.BTest.testBar(BTest.java:12)" }
  ]
}
```

* `result`: `passed`, if all tests ran and none failed, `failed`, if all tests ran and at least one
  failed. Failed tests are a result, not an error of the tool. In the cases of the table below the
  tool fails, with the same JSON.
* `counts`: the tests, that ran (without the ignored ones), the failures (failed assertions), the
  errors (exceptions) and the ignored tests, also of the failed tests, that `maxFailures` cuts off.
* `failures`: `result` is `failure` or `error`. `method` is missing for an error of the whole test
  class, e.g. in a `@BeforeClass` method. `expected` and `actual` are the values of a failed
  comparison, e.g. of `assertEquals` with strings. `trace` is the stack trace without the frames of
  JUnit and of reflection, like the filter of the view *JUnit*, cut after 30 lines; long values are
  cut after 4000 characters.
* `ignored` (only when there are any): the ignored tests with a reason, e.g. an assumption, that
  failed (`Assume`, a skipped script of the [JUnit runner](#scripts-as-junit-tests)), with
  `result` `ignored`, `class`, `method` and `trace`, whose first line holds the reason; at most
  `maxFailures`. A test with `@Ignore` has no reason in RDi and is only counted.
* `truncated`: `true`, if more tests failed or more ignored tests have a reason than
  `maxFailures`.
* `running` (only when the test run did not end normally): the tests, that had started and not
  ended.
* `warnings` (only when the test run did not end normally): why.

| `result` | Reason |
|---|---|
| `timeout` | the test run took longer than `timeoutSeconds`; the tool terminated the launch |
| `stopped` | the test run was stopped in the view *JUnit*. JUnit stops after the running test, so a test, that hangs, ends only with the timeout or with *Terminate* in the view *Console* |
| `aborted` | the launch ended, before all tests ran, e.g. because a test called `System.exit()`, the test VM could not start or the launch was terminated in RDi; the view *Console* shows the output of the test VM. Also, when RDi did not start the launch, e.g. because a dialog of RDi was cancelled |

The tool fails with one of these messages:

| Message | Reason |
|---|---|
| `Launch configuration '...' not found. JUnit launch configurations of RDi: ...` | there is no launch configuration of that name |
| `Launch configuration '...' is of type '...', not of type JUnit or JUnit Plug-in Test. ...` | the launch configuration runs no JUnit tests |
| `The tests were not started, because RDi would ask in a dialog first. ...` | compile errors or files with unsaved changes, see above |
| `The test run was cancelled in RDi.` | the job was cancelled in the view *Progress*; the tool terminated the launch |
| `The launch failed: ...` | RDi could not start the launch, e.g. because the project of the launch configuration does not exist |
| `Argument '...' is missing.`, `Argument '...' must be ...` | `launch` is missing, or an argument has a wrong type or value |

The server handles one call after the other: while the tests run, calls of other tools wait, also
those of other agents.

### workspace_info

Describes the RDi instance, the server runs in: product and version, Eclipse platform, Java,
workspace location, server URL and the open Java projects with their locations and their clean-up
profile, e.g. `iSphere Clean Up Profile (Helios) (project settings)`. Use it to check, which RDi
and workspace an agent talks to. It has no arguments.

### Tools of other plug-ins

Other RDi plug-ins can add tools, and instructions for the agent, to the server. Install them like
any other plug-in and restart RDi; the agent sees them in a new session, e.g. as
`mcp__rdi096__format_rpg`.

| Tool | Plug-in | Content |
|---|---|---|
| `format_rpg` | optional feature *iRPGFormatter iAgentBridge* of iRPGFormatter | formats RPG sources like *iFormat* of RDi, see the [usage of iRPGFormatter](https://github.com/tools-400/irpgformatter-plugin/blob/main/USAGE.md#formatting-by-ai-agents-iagentbridge) |
| `ifs_projects_compile` | optional feature *IFS Projects iAgentBridge* of IFS Projects | compiles a file of a local IFS project on the IBM i like *Build on IBM i*, see the [usage of IFS Projects](https://github.com/tools-400/ifs-projects-plugin/blob/main/USAGE.md#ai-agents-iagentbridge) |
| `ifs_projects_check_syntax` | optional feature *IFS Projects iAgentBridge* of IFS Projects | checks the syntax of an RPGLE or SQLRPGLE file of a local IFS project on the IBM i like *Check Syntax*, see the [usage of IFS Projects](https://github.com/tools-400/ifs-projects-plugin/blob/main/USAGE.md#ai-agents-iagentbridge) |

The message `iAgentBridge server listening on ...` in the view *Error Log* ends with the names of
all tools, that the server offers. A tool of another plug-in, that fails to start, is left out;
the view *Error Log* shows the reason.

## UI tools

For developers of RDi plug-ins: the optional feature *iAgentBridge UI* lets an agent read and
operate the user interface of a **test instance** of RDi, that you started from the workspace, e.g.
to check a new dialog: open it, fill in its fields, press its buttons and look at the result.
Install the feature into the RDi, in which you work, and start the test instance with a launch
configuration, that has the VM argument `-Diagentbridge.uiTools=true`, see [Test
instances](#test-instances). An agent can start and stop it itself, see [Start and stop the test
instance](#start-and-stop-the-test-instance).

The tools never read or change the user interface of the RDi, in which you work. Its server offers
them, but forwards every call to the running test instance, which reads its user interface and
answers; the first line of the answer names the test instance. Only `start_launch`, `stop_launch`
and `list_launches` run in the RDi, in which you work. So Claude Code needs only the entry of your
RDi, e.g. `rdi096`, and a restart of the test instance needs no reconnect.

### Workflow

The server tells the agent at the start of a session, how to test with the UI tools; no skill is
needed. After a change of the user interface of a plug-in project of the workspace of
this RDi, the agent asks you in your language:

* whether to test it: *Yes, this time*, *Yes, this session*, *No, not this time* or *No, not this
  session*;
* which screenshots you want: *Per checked dialog* (the default), *None* or *After every step*;
* whether to save the flow as a [script](#scripts), that `ui_replay` plays again later: *Yes* or
  *No*.

When you tell it to test, it does not ask, and it saves a script only, if you say so. Then it:

1. builds the projects with `get_problems`,
2. starts a test instance with `start_launch`,
3. opens and checks the new user interface and reads [`ui_error_log`](#ui_error_log),
4. plays the scripts of the plug-in in the language of the test instance,
5. saves the flow as a script, if you want it,
6. stops the test instance, if it started it, and reports the steps, the findings, the paths of the
   screenshots, the results of the scripts and what it could not check.

The scripts of a plug-in lie in the folder `ui-scripts` of its UI test project: a project of the
repository of the plug-in, that holds its UI tests and is not shipped. If the plug-in has none, the
agent asks you, where to save a script. The [JUnit runner](#scripts-as-junit-tests) plays them, too:
when you ask the agent to run the scripts, it runs their launch configuration with `run_tests`, in
the background and without taking the focus.

* A test instance, that runs already, keeps running. The agent asks you first in one question,
  whether to restart it and play the scripts, to use it as it is (it may lack the change) with or
  without the scripts, or to skip the test.
* A failing script the agent reports; it changes the script only, when you agree.
* In a script the agent closes dialogs with ENTER (the default button) or ESC, not with the text of
  a button, see [A good script](#a-good-script).
* You answer the sign-on to the IBM i, native dialogs and password prompts yourself. When nobody can
  answer, e.g. in `claude -p`, the agent does not test.
* `workspace_info` lists only Java projects: for a plug-in project without Java code, e.g. one with
  help pages only, tell the agent to test.
* Images for the documentation need a test instance of a launch configuration for images, see
  [Images for the documentation](#images-for-the-documentation). A launch runs with the RDi, that
  starts it: asked for images of another version of RDi, the agent tells you so.
* A changed text of the instructions reaches the agent in a new session, not in a running one.

### ui_snapshot

`ui_snapshot` returns the user interface as indented text: first the workbench (active shell,
focus, perspective, views, editors with *dirty*, shells, an open native dialog), then the widget
tree of a shell, one line per widget: type, text, reference like `[w17]`, label, value, state
(`disabled`, `selected`, `focus`, `default`, ...), a [locator](#locators-and-scopes) in the style
of SWTBot, e.g. `textWithLabel("Port:")` or `button("Browse...", 1)`, and the tooltip. Tables show
their columns and the first 50 rows (a virtual table only its visible rows), lists their first 50
items, trees their expanded items, progress bars, scales and sliders their value and range, e.g.
`value="40" range=0..100`, the LPEX editor its name, number of lines and cursor. A reference stays
valid, as long as the widget lives.

```
display: activeShell="Preferences" focus=tree [w2]
workbench: perspective "Resource" (org.eclipse.ui.resourcePerspective), activePart "Project Explorer"
views: "Project Explorer" (org.eclipse.ui.navigator.ProjectExplorer), "Outline" (org.eclipse.ui.views.ContentOutline)
editors: none
shells: "runtime-iagentbridge-en - Resource - IBM Rational Developer for i" [w9], "Preferences" [w1] modal
shell "Preferences" [w1] modal active
  tree [w2] focus
    item "General" [w3] collapsed
    item "iAgentBridge" [w4] selected
  group "Connection" [w10]
    text [w11] label="Port:" value="39196" locator=textWithLabel("Port:")
  button "Apply and Close" [w20] default locator=button("Apply and Close")
(7 nodes)
```

| Argument | Type | Default | Content |
|---|---|---|---|
| `shell` | string | the active shell | reference or title of a shell, or `all` for all visible shells |
| `ref` | string | – | reference of a widget, e.g. `w17`: only its sub tree |
| `maxNodes` | integer | 400 | number of widgets, after which the snapshot is cut |
| `toolItems` | boolean | false | also show the tool bars and their items |

### ui_screenshot

`ui_screenshot` returns a PNG image of a shell or a control and saves it in
`%TEMP%\iagentbridge\screenshots\` (the folder keeps the newest 50 images). The image is right, also
when other windows cover the test instance; the test instance is not brought to the front. Windows
draws a shell with its title bar, menu bar and frame, as on the screen; the invisible borders for
resizing are cut off, the gray border of one pixel goes around it like on the screen, and outside of
the round corners of Windows 11 the image is transparent. The controls draw the image of a control,
and of a shell with `titleBar: none`, themselves, without title bar and menu bar. No image shows the
underlines of the mnemonics or the focus rectangles, which Windows shows after a key, also one in
another window. If Windows cannot draw the shell, e.g. when it is minimized or maximized, the image
has no title bar, and the result says why; with `file` it is an error. With `file` the result names
the values of the rendering, in which the image was taken, e.g. `rendered with
{"swt":4950,"dpi":96,...}`, see [Images for the documentation](#images-for-the-documentation).

| Argument | Type | Default | Content |
|---|---|---|---|
| `shell` | string | the active shell | reference or title of a shell |
| `ref` | string | – | reference of a control instead of a shell; not together with `shell` |
| `maxWidth` | integer | 1280 | wider images are scaled down to this width |
| `returnImage` | boolean | true | `false` saves the image only and returns its path, e.g. for screenshots for you, that the agent need not see |
| `file` | string | – | absolute path of a PNG file, to which the image is written in full size, e.g. for the documentation; missing folders are created, an existing file is replaced. An image under a folder `nl/<language>`, e.g. `nl/de/` or `nl/pt_BR/`, the rule of the Eclipse help, is written only in a test instance of that language; a folder after `nl`, that is no language, e.g. `nl/images/`, does not count |
| `width`, `height` | integer | – | size of the shell with its border and title bar, set before the image, so that every image has the same size; both together, 100 to 10000. The shell keeps the size after the image |
| `titleBar` | string | `active` | the title bar of a shell: `active` - without the tint of Windows 11, the same at every run, needs RDi 9.8 or later; `inactive` - gray, as a window in the background has it; `tinted` - active, as Windows tints it by the wallpaper and the place of the window; `none` - the content only. Not with `ref` |
| `titleBarColor` | string | the preferences | color `#RRGGBB` of the active title bar; without it, the color of the page *iAgentBridge > UI tools* of the preferences (by default `#EEF4F9`), if it sets one, see [Preferences](#preferences), else none: Windows draws the title bar without its tint, white with its default settings; needs `titleBar: active` and RDi 9.8 or later. An image for the documentation records the color, that it got, so that its script draws the same title bar, whatever the preferences say |
| `mark` | array | – | frames around widgets of the image, e.g. `[{"ref":"w17"}]`, see [Marks](#marks) |

With `file`, the image is a step of the journal, see [Scripts](#scripts). Without `file`, a title
bar or a size, that the test instance cannot give, becomes the next best one with a hint, e.g. the
title bar `tinted` instead of `active` in RDi 9.6.

#### Marks

An entry of `mark` names a widget of the latest snapshot with `ref`, and optionally `area`,
`padding`, `color`, `lineWidth` and `radius`. Its frame has smoothed corners; by default it is red
(`#FF0000`), 2 pixels wide, with the radius 10 and 3 pixels free, in the style of markings drawn by
hand in Paint.NET. `color` is `#RRGGBB`, `lineWidth` 1 to 10 pixels, `radius` 0 to 50 pixels (0 for
square corners; a radius larger than the frame allows becomes round ends). A value, that a mark
does not name, comes from the page *iAgentBridge > UI tools* of the preferences, see
[Preferences](#preferences). An image for the documentation records all four values in each mark,
so that its script draws the same frames, whatever the preferences say; a script without them
takes the defaults above. `area: text` frames the visible text, the pixels,
that stand out from the background of the widget; `area: control` the whole control. The default
depends on the kind of the widget: the text of text fields, combos (without the button of the list),
labels, links, spinners, check boxes and radio buttons (with their box), tree items and rows (without
their icon), the whole control of groups, buttons, tables, trees and all others. A field without
text is framed as a whole, with a hint.
`padding` is the number of free pixels between the area and the line, 0 to 50. A frame
stays inside the image, in an image with the title bar inside its gray border, and is cut off at
its edge. A widget in another shell, one that is not visible, one that its parent shows only partly
or not at all, e.g. a tree item scrolled out of its tree, and a frame outside of the image are an
error: else the frame would mark the widget, that lies at its place. A widget, that its parent
shows only partly, e.g. a group under the scroll bar of a page, the agent shows by a larger shell
(`width` and `height`); if the screen does not allow it, it reports it. `ui_screenshot` does not
change the size by itself, so that an image keeps the size of its step.

### Actions

The actions operate the test instance like a user. They send the events of the mouse and the
keyboard to the widgets in the order, in which SWTBot sends them, without the mouse and the keyboard
of the operating system, so you can go on working, while an agent operates the test instance. Before
an action, the tool checks, that the widget is visible and enabled, that no dialog blocks its shell,
and that a row or a tree item still shows the text of the last snapshot. An action on a widget of a
view or an editor activates it first, like a click into it, so that e.g. the items of a context menu
work with its selection. Afterwards it returns the snapshot of the active shell; `snapshot: false`
turns it off. The line after the name of the test instance names the number of the action in the
journal, e.g. `journal #12`, see [Scripts](#scripts). A dialog, that an action opens, may come on top of your
windows, e.g. when the test instance runs in the debugger; it is put behind all other windows then,
so that it does not cover your work, and flickers briefly. The UI tools read it all the same. The
page *iAgentBridge > UI tools* of the preferences lets it lie on top instead, see
[Preferences](#preferences).

| Tool | Arguments | Content |
|---|---|---|
| `ui_click` | `ref`, `double` (false) | clicks a push button, a checkbox, radio or toggle button, a link (its first hyperlink), a tab, a tool item, a row of a table or an item of a tree; `double: true` double clicks a row or an item, e.g. to open a file |
| `ui_type` | `ref`, `text`, `clear` (true), `submit` (false) | types into a text field, an editable combo, a StyledText or a spinner (an integer); `clear: false` inserts at the cursor (text fields and StyledText only); `submit: true` sends DefaultSelection to the field, e.g. for a filter field. Afterwards the field gets KeyUp and FocusOut, so that a preference page checks the value like after typing |
| `ui_select` | `ref`, `values` | selects entries of a combo or a list, rows of a table by the text of their first column, or items of a tree by paths like `General > Editors`: the levels of a path are expanded, and the tool waits for the next level, which e.g. *Remote Systems* creates later. A virtual table is searched in its visible rows only |
| `ui_check` | `ref`, `checked` | checks or unchecks a checkbox, a toggle button, a radio button (only `true`) or a row or tree item with a check box; nothing is done, if the state is right already |
| `ui_menu` | `path`, `ref` | selects an item of the menu bar of the active shell, e.g. `Window > Preferences...`, or with `ref` of the context menu of a widget, a row or a tree item. Mnemonics, shortcuts and `...` at the end do not matter; the texts depend on the language of the test instance. A wrong path returns the items of the menu |
| `ui_key` | `keys`, `ref` | without `ref` ESC, which closes the active dialog, or ENTER, which clicks its default button; with `ref` keys like `Ctrl+S`, `F5` or `Shift+Tab` to that widget. They work in widgets, that draw themselves, like the LPEX editor, not in native text fields (use `ui_type`), and they never trigger shortcuts of the workbench (use `ui_command`, e.g. `org.eclipse.ui.edit.delete` for DELETE in the LPEX editor) |
| `ui_command` | `id`, `parameters` | executes an Eclipse command, e.g. `org.eclipse.ui.window.preferences`, independent of the language |
| `ui_wait` | one of `shell`, `text`, `gone`, `jobsIdle`; `timeoutSeconds` (10, at most 60) | waits for a shell with a title, a text in the active shell (searched like the snapshot shows it), the end of a shell or a widget (an unknown reference is an error), or the end of all jobs, and returns the snapshot. While it waits, the server of the RDi, in which you work, answers no other call |
| `ui_lpex` | `ref`, `from` (1), `to` (`from` + 199, at most 500 lines), `line`, `column` (1), `text` | reads lines of the LPEX editor with their numbers, the cursor and the changes, or sets the cursor and inserts text at it; the text is inserted also in replace mode, not into a read-only document. Keys like ENTER with `ui_key`; DELETE is no key of LPEX in RDi, use `ui_command` with `org.eclipse.ui.edit.delete` |

When an action opens a modal dialog, it returns only, when the dialog is closed. The tool then
answers `The action has not returned yet - a dialog is open.` with the snapshot of the dialog; if
the action fails later, the next UI tool reports it at the top of its result, after the number of
the journal, if the call is recorded. Commands, that depend on the active part, e.g. *Save*, may be
disabled, while the test instance is in the background: save in the LPEX editor with `ui_key` and
`Ctrl+S`.

### ui_error_log

`ui_error_log` returns the newest entries of the error log of the test instance (`.metadata/.log`),
e.g. exceptions, that the user interface does not show, with their child entries (at most 20 per
entry) and stack traces (at most 30 lines; messages at most 2000 characters). It answers also,
while the UI thread is busy. It reads the current log only; the line before the entries says, when
earlier entries of the session are in a backup `.bak_*.log`. Failures of earlier actions come at the top of
the result, like with the other UI tools, which put them after the number of the journal, if the
call is recorded.

| Argument | Type | Default | Content |
|---|---|---|---|
| `since` | string | `session` | `session` for the entries since the start of the test instance, or a time like `2026-11-26T08:00:00` in the time zone of the computer |
| `severity` | string | `warning` | `error` for errors only, `warning` for errors and warnings, `info` for all entries |
| `maxEntries` | integer | 20 | number of the newest entries, that are returned, at most 100 |

### Limits and errors

Password fields have no value, also those, that only show an echo character like the sign-on
dialog of RSE, and the actions never type into them. Native dialogs of Windows, e.g. *Open File*,
are no widgets: the snapshot only reports `native dialog open`, and the actions are rejected, until
you close the dialog. When RDi is not in the foreground, the operating system shows no active
shell; then the deepest visible shell, that no modal dialog blocks, counts as active, modal shells
first. Of two modal dialogs side by side the one opened last is active.

Most error texts of the UI tools and of the tools, that start and stop the test instance, end with a
hint for the agent, what to do next, e.g. to check the result with `ui_snapshot` before it repeats
an action, or to ask you.

| Error | Meaning |
|---|---|
| `No test instance with the UI tools is running. ...` | start a test instance; the message names the launch configurations with `-Diagentbridge.uiTools=true` |
| `Several test instances with the UI tools are running: ...` | stop all but one, e.g. with `stop_launch` |
| `... does not accept connections yet - still starting?` | the test instance is still starting, or its server is not running |
| `... did not answer within 30 s - stopped in the debugger? ...` | the test instance stops at a breakpoint, or the port of its launch configuration is the port of the RDi, in which you work |
| `... rejected the token (HTTP 401) ...` | the test instance reads the token file, and the token was renewed with *New Token* after it started: restart it; or another server answers at the port |
| `The workbench of the test instance has ended. ...`, `The display of the test instance has ended. ...`, `No shell of the test instance is visible. ...` or `The test instance has no workbench window. ...` | the test instance ends or is still starting; `list_launches` shows, whether it runs |
| `UI thread busy for 10 s - ...` | a long operation, a thread stopped in the debugger or a native dialog blocks the user interface of the test instance |
| `Ref w17 is unknown or outdated, take a new snapshot.` | the widget does not exist any more |
| `Ref w17 now shows "..." instead of "..." - its viewer was refreshed. ...` | the viewer reuses its rows or items after a refresh; take a new snapshot |
| `The shell "..." is blocked by the modal dialog "..." ...` | operate or close the dialog first |
| `The native dialog "..." is open. ...` | close the native dialog in the test instance by hand |
| `... is a password field. ...` | enter passwords in the test instance yourself |
| `Not executed - UI thread busy for 20 s. ...` | the action did not run and will not run; repeat it later |
| `UI thread busy for 20 s - the action is still running. ...` | the action runs; take a snapshot later instead of repeating it |
| `The earlier action ... failed: ...` | an action, that had opened a dialog, failed after the dialog was closed |
| `A listener of the action failed: ...` | code of the test instance threw an exception during the action |
| `The command '...' is not enabled in the current state of the workbench. ...` | the command has no enabled handler now, see [Actions](#actions) |

### Scripts

The test instance keeps a journal of the newest 1000 actions, waits, checks and images since its
start, each with the scope and the locator of its widget. `ui_journal` turns a part of it into a
script, and `ui_replay` plays scripts again, e.g. after the next change, without an agent operating
each step. The journal ends with the test instance: the agent reads it before `stop_launch`.

| Tool | Arguments | Content |
|---|---|---|
| `ui_expect` | `ref` with `text`, `value`, `state` and `contains` (false); or `shell`; or `gone` | checks a state and records the check, so that a script checks it, too: the text, the value or the state words of a widget, a row or a tree item, as the snapshot shows them - `selected`, `checked`, `disabled`, `expanded`, `collapsed`, `default`, `focus`, `active`, `modal`, negated with `not`, e.g. `not disabled` for a button; `contains: true` compares text and value by containing. `shell`: a visible shell with this title; `gone`: the title of a shell or a reference, that is closed or hidden. It sends no events. A check, that is not met, is an error and stays out of a script |
| `ui_journal` | `since` (1), `to` (the last), `format` (`script`, `text` or `swtbot`), `file`, `overwrite` (false), `description` | returns the journal as a script for `ui_replay`, as one line per entry, also the failed and pending ones, or as the code of a [SWTBot test](#swtbot-tests). `since` and `to` are numbers of the journal, which the answer of every recorded call names in the line after the name of the test instance: of the actions, `ui_wait`, `ui_expect` and `ui_screenshot` with `file`. With `file`, an absolute path, it writes the script there - missing folders are created, an existing file only with `overwrite: true` - and returns a summary. The script has the language of the test instance |
| `ui_replay` | `file`, `waitSeconds` (10, at most 60), `timeoutSeconds` (50, at most 600), `screenshots` (false) | plays a script, or all scripts `*.json` of a folder by their names, see [Replay](#replay) |

A script is JSON with one step per line. A step has the arguments of its tool, with `scope` and
`locator` instead of `ref`; for a tree item or a row, whose locator names its tree or table, also
`item` (the texts from the root) or `row` (the text of its first column). This script of a test
instance in German opens the preferences, selects two pages, checks, that the dialog is open, and
closes it with ESC:

```json
{
  "format": "iagentbridge-ui-script/1",
  "description": "Benutzervorgaben: Editoren, Ant, ESC",
  "language": "de",
  "steps": [
    {"tool":"ui_command","scope":"workbench()","id":"org.eclipse.ui.window.preferences"},
    {"tool":"ui_select","scope":"shell(\"Benutzervorgaben\").bot()","locator":"tree()","values":["Allgemein > Editoren"]},
    {"tool":"ui_click","scope":"shell(\"Benutzervorgaben\").bot()","locator":"tree()","item":["Ant"]},
    {"tool":"ui_expect","shell":"Benutzervorgaben"},
    {"tool":"ui_key","scope":"shell(\"Benutzervorgaben\").bot()","keys":"ESC"},
    {"tool":"ui_expect","gone":"Benutzervorgaben"}
  ]
}
```

A script may name, what it needs beyond the test instance, in the field `requires`, a string or an
array of strings, e.g. `"requires": "host"` for a script, that needs a connection to the IBM i.
`ui_journal` does not write it: add it by hand. `ui_replay` plays such a script all the same; the
[JUnit runner](#scripts-as-junit-tests) skips it.

**Not in a script** are actions, waits, checks and images, that failed, actions on a widget without
a locator, e.g. *Minimize* of a part stack, which SWTBot does not see either, images with a mark of
such a widget, which `ui_replay` could not renew, and `gone` with a reference, which is valid in one
session only; `ui_journal` names them and pending actions in its result.

#### Locators and scopes

A locator names a widget, as SWTBot 3.1.0 finds it in its scope: by its text (`button("OK")`,
`checkBox("Replace")`, `cTabItem("General")`, `label("Port:")`), by the label in front of it
(`textWithLabel("Port:")`), by its tooltip (`toolbarButtonWithTooltip("Refresh")`), by its ID
(`withId("...")`) or by its type and index (`tree(1)`). A group has the locator `group("...")` with
its text, e.g. for a mark around it, see [Marks](#marks); SWTBot has none, so its code has a comment
there. The index counts the widgets, that the same locator finds before it, e.g.
`button("Browse...", 1)` for the second one. The scope is the object of SWTBot, in which the widget
lies: `shell("...").bot()` for a dialog, `viewById("...").bot()` for a view, `viewById("...")` for
the items of the tool bar of a view, `editorByTitle("...").bot()` for an editor and `workbench()`
for the rest of the window of the workbench. The snapshot shows the locator, the journal adds the
scope. A step of `ui_wait` has neither: its condition names, what it waits for. A locator with a
text or a label depends on the language of the test instance, and an index changes, when a widget is
added in front: give important widgets of your plug-in an ID with
`setData("org.eclipse.swtbot.widget.key", "...")`, then the locator is `withId("...")`. SWTBot finds
only the first of two editors with the same name or of two views with the same ID: the widgets of
the later one get the scope `workbench()`, in which their locator separates them, e.g. by an index;
the items of the tool bar of such a view get no locator. A view, that was dragged out of the window,
lies in a shell without title: its scope is `shell("").bot()`, which fits every dialog without a
title.

#### Replay

`ui_replay` plays the steps of each script with the tools. A step waits up to `waitSeconds` for its
target: its scope and its widget are there and visible, for an action also enabled. A step without a
widget, e.g. ESC or a command, waits, until the shell of its scope is active, and `ui_expect` with
`shell` or `gone` for the shell. A script ends at its first failing step; then `ui_replay` closes
the dialogs, that the script opened, like *Cancel*, so that the next script begins clean; a
question, that a dialog asks then, is closed like ESC, and dialogs, that stay open, e.g. a wizard,
that refuses *Cancel*, or a dialog, whose closing throws an exception, are named, the latter with
the exception, because the next script begins with them. A script, whose steps passed, fails, if the
error log has new errors; a script is skipped, if it was recorded in another language than the one
of the test instance (the language counts, not the country: `de` fits `de_DE`). Steps of
`ui_screenshot` write their images only with `screenshots: true`. The steps are not recorded in the
journal. A failure of an earlier action, that ended after its tool had returned, comes first in the
result; a failure of an action of a script, that ends after the script, e.g. because the closing of
the dialogs lets the action go on, is named under the script. A failed script is a result, not an
error of the tool:

```
Scripts: 1 passed, 1 failed, 0 stopped, 1 skipped, 0 not run.
passed C:\...\ui-scripts\a-preferences.json: 6 steps in 1.3 s.
failed C:\...\ui-scripts\b-broken.json: step 3 of 6 {"tool":"ui_click","scope":"shell(\"Benutzervorgaben\").bot()","locator":"button(\"Gibt es nicht\")"}: button("Gibt es nicht") not found in shell("Benutzervorgaben").bot() after 3.0 s.
  Closed the dialogs of the script: "Benutzervorgaben".
  Snapshot of the active shell:
  ...
skipped C:\...\ui-scripts\c-english.json: written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en.
```

`timeoutSeconds` is the time for all scripts; a step of `ui_wait` waits at most the time, that is
left. A script, whose step does not find its target or whose `ui_wait` does not see its condition
before the end of the time, is *stopped*, with the new errors of the error log; an action, that
fails after its target was found, fails the script. The line of counts names the stopped scripts
apart from the failed ones, and when the time is up, the result asks to call `ui_replay` again for
the scripts, that stopped or did not run. After the end the tool may need up to 30 s more, if the
user interface of the test instance is busy: for an action, that runs, the snapshot and the closing
of the dialogs. Without the `timeout` of the entry of the server Claude Code ends the call after
60 s, so `timeoutSeconds` must then be at most 28, below its default of 50: the RDi, in which you
work, waits up to 30 s longer than the scripts, and its own answer needs time, too. With the
`timeout`, that the command of the quick start sets, `timeoutSeconds` can be up to 600, see [Time
limits of Claude Code](#time-limits-of-claude-code). While the scripts run, the server answers no
other call.

#### A good script

A good script starts with `ui_expect` on the state, from which it starts, e.g. that a radio
button is selected, checks with `ui_expect`, what the change shall show, and leaves the test
instance in the state, in which it found it, e.g. with *Restore Defaults* and *Apply*. A script runs
in the state of the test instance, in which it starts. Texts may differ between the versions of
RDi, e.g. *OK* in RDi 9.6 and *Apply and Close* in RDi 9.8 and 9.9 for the same button of the
preferences: close a dialog with ENTER (its default button) or ESC instead of the button, and give
important widgets an ID.

#### Images for the documentation

The agent takes these images in a test instance of a launch configuration *iAgentBridge Images 9.8
(en)* or *(de)*, the same for RDi 9.6 and 9.9, see [Test instances](#test-instances): by default the
one of the version of the RDi, in which you work, in English. `ui_screenshot` with `file`, and with
`width` and `height` for the same size of every image, is a step of the journal; the agent saves the
flow with `ui_journal` in the folder `image-scripts` of the project of the image, or asks you,
where, if the project has none. `ui_journal` with `file` writes the path of the image relative to
the folder of the script, if both lie on the same drive, so that the folder can be moved with its
images, and `ui_replay` with `screenshots: true` writes the images again, e.g. after a change of a
dialog. An image of the window of the workbench is named by `workbench()` in the script, not by its
title, which changes with the perspective and the editor. An image is the same byte for byte at
every run, whether the test instance is in front or behind other windows: `git status` shows only
the images, that changed. Not so with `titleBar: tinted`, which changes with the wallpaper and the
place of the window. `ui_replay` adds a hint of an image, e.g. that a field without text is framed
as a whole, to the line of the script, that passed.

A script with images needs the field `language` and the field `rendering`, which `ui_journal`
writes: the values, on which the look of an image depends - the version of SWT, the operating
system, the DPI, the property `swt.autoScale`, the theme and the font of dialogs, e.g.

```json
"rendering": {"swt":4630,"os":"Windows 11 10.0","dpi":96,"autoScale":"default","theme":"default","font":"Segoe UI 9"}
```

`ui_replay` with `screenshots: true` plays such a script only in a test instance with the same
values; else it fails before its first step and names the differences, e.g. `dpi 120 instead of
96`. Images of a plug-in of your own need a launch configuration like *iAgentBridge Images 9.8 (en)*
with your plug-ins, whose name contains `Images`, the version of RDi and the language like it, e.g.
*My Plug-in Images 9.8 (en)*: the agent finds it by this name.

#### Errors of the scripts and the images

| Error | Meaning |
|---|---|
| `Expectation not met: ...` | the state is another one than expected; check the code or the expectation |
| `Give one of 'ref', 'shell' and 'gone'.`, `Give 'text', 'value' or 'state' with 'ref'.`, `Unknown state '...'. ...` | wrong arguments of `ui_expect` |
| `The journal has no actions ...` | no error: the journal is empty, or `since` and `to` name no entry, and `ui_journal` writes no file; the answer of a recorded call names its number after the name of the test instance |
| `The file ... exists. Give 'overwrite': true to replace it.` | `ui_journal` does not replace a script without `overwrite` |
| `There is no file or folder ...`, `The folder ... has no scripts (*.json).` | `file` of `ui_replay` names no script |
| `The image ... belongs to the language 'de' (folder nl/de), the test instance runs in 'en'. ...` | take the image in a test instance with `-nl de`, e.g. *iAgentBridge Images 9.8 (de)* |
| `The shell is ... instead of ...: the screen limits its size. The image is not written: ...` or `...: it cannot be smaller. The image is not written: ...` | give a size, that fits on the screen and is not below the minimum size of the shell; without `file` the image is taken with the size, that the shell got |
| `No image: the title bar 'active' needs the function DwmSetWindowAttribute, ...` | RDi 9.6: give `titleBar` `inactive`, `tinted` or `none`; for images, that stay the same, `inactive` or `none` |
| `No image: the shell is minimized, restore it.`, `No image: the shell is maximized, restore it.` | restore the window of the test instance |
| `No image with the title bar: the image of the window differs from the one of its controls: ...` | Windows did not draw the window right; take it again, or give `titleBar: none` for the content only |
| `The mark w17 is not in the image: ...`, `The mark w17 is not visible.`, `The mark w17 lies outside of the image.` | the widget of the mark lies in another shell, is hidden or outside of the image |
| `The mark w17 is not visible in its parent, e.g. scrolled out of a tree: scroll it into view.` | scroll the widget of the mark into view, e.g. the item of a tree |
| `The mark w17 is only partly visible in its parent: make the shell larger with 'width' and 'height' ...` | give a larger size, so that the parent shows all of the widget, e.g. a page without scroll bar |
| `... a script with images needs the field 'language' ...`, `... a script with images needs the field 'rendering'. ...` | add the field: `language` with the language of the images, `rendering` with the values, that the message names |
| `... its images are not written, the rendering differs from the script: ...` | play the script in a test instance with the same values, or record it again |

### Scripts as JUnit tests

The plug-in *iAgentBridge UI Test Runner* of the feature *iAgentBridge UI* plays the scripts of a
folder as JUnit tests, without an agent: one test per script, with the rules of `ui_replay`. A test
class of the UI test project names the folder of its bundle:

```java
@RunWith(UiScriptRunner.class)
@UiScriptFolder("ui-scripts")
public class UiScriptsTest {
}
```

The project needs `Require-Bundle: org.junit, de.tools400.iagentbridge.ui.testrunner` in its
`MANIFEST.MF`. Run the class as *JUnit Plug-in Test*, with *Run As* in RDi or with `run_tests`, in a
launch configuration like *iAgentBridge UI Tests (de)* of the [repository of
iAgentBridge](https://github.com/tools-400/iagentbridge-plugin/tree/main/eclipse), in the projects
*iAgentBridge Launches (RDi 9.6)*, *(RDi 9.8)* and *(RDi 9.9)*:

* *Run in UI thread* cleared on the tab *Test*: the steps wait for the user interface, which runs
  in a thread of its own; else every script fails with a hint.
* A workspace of its own, cleared at every run without a question: a script cannot rely on a
  connection to the IBM i, and nobody signs on there. A script with `requires`, see
  [Scripts](#scripts), is skipped; play it with `ui_replay` in a test instance.
* *Clear the configuration area before launching* on the tab *Configuration*: else a change of
  `plugin*.properties` alone shows the old names of `plugin.xml`, which the extension registry keeps
  in a cache there.
* `-nl de` for scripts in German: a script of another language is skipped.
* `-nosplash`, because `run_tests` does not add it, and `-Diagentbridge.serverEnabled=false`, so
  that the server of the test does not take the port of the RDi, in which you work.
* The plug-ins of the test instance plus the runner and the UI test project.

A failed script fails its test with the step, the reason, the new errors of the error log, the
closed dialogs and the snapshot of the active shell; the failure has no stack trace. A stopped
script fails, too. A skipped script is an assumption, that failed: the view *JUnit* shows it as
ignored. Each script gets up to 600 s, each step waits up to 10 s for its target. Late failures of
actions, that end after their script, e.g. of a listener after a dialog closed, are one failure of
the test class after the last script, each with the name of its script; those, that end before a
failed or stopped script has closed its dialogs, are in the failure of its test. Steps of
`ui_screenshot` write their images only with `-Diagentbridge.uiScripts.screenshots=true` in the VM
arguments.

| Error of the test class | Meaning |
|---|---|
| `The class ... needs the annotation @UiScriptFolder ...` | the annotation is missing |
| `The bundle ... has no folder ...`, `The folder ... has no scripts (*.json).` | the folder of the annotation is missing in the bundle or has no scripts |
| `The class ... lies in no bundle: run it as JUnit Plug-in Test.` | the class runs as *JUnit Test* |

| Failure of every test | Meaning |
|---|---|
| `The scripts cannot run in the UI thread: ...` | *Run in UI thread* is set |
| `The scripts need a workbench: ...` | the launch configuration runs *[No Application] - Headless Mode* instead of a product or the application of the workbench |

### SWTBot tests

`ui_journal` with `format: swtbot` turns the same steps as a script into a test of SWTBot 3.1.0 in
Java: the imports and the helper methods of the test class, then the body of a test method with a
comment per step. It is plain SWTBot without iAgentBridge, for the runner of JUnit 4 - not
`SWTBotJunit4ClassRunner` or `SWTBotTestCase`, which take an image of the whole screen at a failure.
The test `PreferencesUiToolsTest` of the SWTBot test project of iAgentBridge, made so from the flow
of the script `preferences-ui-tools.json` in a test instance in German, begins and ends so:

```java
SWTWorkbenchBot bot = new SWTWorkbenchBot();
// #4 ui_command
command("org.eclipse.ui.window.preferences");
// #5 ui_wait
waitForShell("Benutzervorgaben", true, 15000);
// #6 ui_select
treeItem(bot.shell("Benutzervorgaben").bot().tree(), "iAgentBridge", "UI-Tools").select();
// #7 ui_expect
assertTrue(bot.shell("Benutzervorgaben").bot().radio("Im Hintergrund: hinter alle anderen Fenster legen (sie flackern kurz)").isSelected());
...
// #15 ui_key
defaultButton(bot.shell("Benutzervorgaben")).click();
// #16 ui_expect
waitForShell("Benutzervorgaben", false, 10000);
```

A step is `bot.`, its scope, its locator and the call of SWTBot, see [Locators and
scopes](#locators-and-scopes): one bot per scope, no keys and no `activate()`.

| Step | SWTBot code |
|---|---|
| `ui_click` | `click()` of a button, checkbox, radio or toggle button, link or tool item, `activate()` of a tab, `select()` or `doubleClick()` of a row or a tree item |
| `ui_type` | `setText()`, for a spinner `setSelection()`, then `typed()`; with `submit` also `submit()` |
| `ui_select` | `setSelection()` of a combo, `select()` of a list, of rows of a table or of tree items |
| `ui_check` | `select()` or `deselect()` of a checkbox, `press()` or `unpress()` of a toggle button, `click()` of a radio button, `check()` or `uncheck()` of a row or a tree item |
| `ui_menu` | `menu().menu("Window", "Preferences...").click()` of the shell, with `ref` `contextMenu().menu(...).click()` of the widget |
| `ui_key` | ESC `close()` of the shell, ENTER `defaultButton(...).click()`; keys to a widget become a comment |
| `ui_command` | `command(id, parameters ...)` |
| `ui_wait` | `waitForShell()`, `waitForText()` or `waitForJobs()`, with the timeout of the step |
| `ui_expect` | `assertEquals()`, `assertTrue()` or `assertFalse()` of the text, the value and each state; `shell` and `gone` `waitForShell()` with 10 s, as long as the JUnit runner waits for a target |
| `ui_lpex`, `ui_screenshot` | a comment |

The code has only the helper methods, that it calls:

* `workbench()` - the window of the workbench, the scope `workbench()`: its title changes with the
  workspace and the perspective.
* `command()` - an Eclipse command, asynchronously, because it may open a modal dialog.
* `treeItem()` - a tree item by its texts from the root: it expands each level and waits for the
  next one, like `ui_select`.
* `typed()` and `submit()` - KeyUp and FocusOut like `ui_type`, and DefaultSelection: `setText()` of
  SWTBot sends neither, so a preference page would not check the value.
* `defaultButton()` - the default button of a dialog, which ENTER clicks: its text differs between
  the versions of RDi.
* `waitForShell()` - `ui_wait` and `ui_expect` with `shell` and `gone`: like the UI tools it counts
  only visible shells, `Conditions.waitForShell()` of SWTBot also a hidden one.
* `waitForText()` and `waitForJobs()` - `ui_wait` with `text` and `jobsIdle`.
* `withoutMnemonic()` - a text of a button without `&`, as `ui_expect` compares it.

What SWTBot cannot do - the LPEX editor, keys to a widget, images for the documentation, a group by
its text - becomes a comment `// not in SWTBot: ...` with the step; the result names these steps.
SWTBot compares the texts of menu items exactly, also `...` at the end, which `ui_menu` ignores:
check the texts of a menu path.

**Installation of SWTBot.** SWTBot tests need SWTBot 3.1.0 in the RDi, in which you work; the
scripts and their JUnit runner do not. Its installation is in [README.md](README.md#installation).

**Test project.** Put the SWTBot tests into a project of their own, apart from the UI test project
with the scripts, which then needs no SWTBot. For the code of `ui_journal` its `MANIFEST.MF` needs
`Require-Bundle: org.junit, org.hamcrest.core, org.apache.log4j, org.eclipse.swtbot.swt.finder,
org.eclipse.swtbot.eclipse.finder, org.eclipse.core.runtime, org.eclipse.ui`: the classes of SWTBot
name the logger of log4j in their signatures, and without `org.apache.log4j` RDi reports
`The type org.apache.log4j.Logger cannot be resolved` for some calls. Run the tests as *JUnit
Plug-in Test* in a launch configuration like the one of the [JUnit runner](#scripts-as-junit-tests),
with the SWTBot test project instead of the runner and the UI test project, and with
`org.eclipse.swtbot.swt.finder`, `org.eclipse.swtbot.eclipse.finder`, `org.hamcrest.library` and
`org.apache.log4j` among the target plug-ins, e.g. *iAgentBridge UI SWTBot Tests (de)* of the
projects *iAgentBridge Launches (RDi 9.6)*, *(RDi 9.8)* and *(RDi 9.9)* in the [repository of
iAgentBridge](https://github.com/tools-400/iagentbridge-plugin/tree/main/eclipse).

**Focus.** SWTBot may take the focus from the window, in which you type: some of its calls, e.g.
`select()` of a tree item, call `forceActive()` of the shell, and its keyboard (`typeText()`,
`pressShortcut()`), which the code of `ui_journal` does not use, types into the window in front. So
the agent runs SWTBot tests only, when you tell it to.

### Start and stop the test instance

Three tools run in the RDi, in which you work: they start and stop its launch configurations of the
types *Eclipse Application* and *JUnit Plug-in Test*, without a build and without a dialog. One more
tool, `ui_close`, runs in the test instance, like the other UI tools.

| Tool | Arguments | Content |
|---|---|---|
| `list_launches` | – | the running launches of the two types with type, mode, port of iAgentBridge, *UI tools* and start time, in debug mode also *stopped in the debugger* and the last result of hot code replace; a start, that still waits for a dialog of RDi; the launch configurations, that `start_launch` can start, test instances with the UI tools marked |
| `start_launch` | `name`, `mode` (`run` or `debug`, default `run`), `timeoutSeconds` (180, at most 600) | starts the launch configuration `name`, e.g. `iAgentBridge (de)`, as it is saved, but without a splash screen, which would take the focus from your work: it adds `-nosplash` to the program arguments, unless they contain it. It clears the configuration area of the launch, if it is the one of PDE (the default), because the extension registry keeps the names of `plugin.xml`, translated with `plugin*.properties`, in a cache there, which a change of the properties alone does not renew: the test instance would show the old names. A configuration area of your own stays as it is. With `-Diagentbridge.port` in its VM arguments (also with a variable) it waits, until that port answers, checks, that the instance at the port has the workspace of the launch configuration, and names a modal dialog, that the test instance shows, e.g. the sign-on to the IBM i, which you answer yourself; without the port it checks, that the process runs. The time counts from the call |
| `stop_launch` | `name` (default: the only running test instance with the UI tools), `force` (false), `timeoutSeconds` (60, at most 600) | a test instance with the UI tools closes its workbench with `ui_close`, and the tool waits for its end; with unsaved changes it rejects and names them. Everything else ends with *Terminate*: without the UI tools, with `force: true`, stopped in the debugger, when its server does not answer, rejects the token or its port belongs to another process, and after `timeoutSeconds` |
| `ui_close` | – | in the test instance: closes its workbench without a question. Open dialogs, e.g. the sign-on to the IBM i, it closes first like with *Cancel*. With unsaved changes in an editor or a view it rejects and names them. `stop_launch` calls it and waits for the end |
Before the start, `start_launch` checks, what RDi would ask about in a dialog, and rejects then with
the reason:

* the launch configuration asks for a value at the start (`${string_prompt}`, `${password_prompt}`,
  ... in its arguments or its workspace) or whether its workspace shall be cleared;
* another process, e.g. a running instance, has locked its workspace;
* projects of the launch - the plug-in projects of the launch configuration and the feature
  projects - have errors: compile errors and, for an *Eclipse Application*, errors of PDE, e.g. a
  missing bundle in a `MANIFEST.MF`. `get_problems` builds the projects and shows the errors;
* files of these projects have unsaved changes in an editor, also on a form page, e.g. of the editor
  of a `MANIFEST.MF`;
* it runs already, another test instance with the UI tools runs (the UI tools work with one only),
  or its port is in use by another process;
* an earlier start still waits for an answer in a dialog of RDi.

PDE does not validate the plug-ins at the start: a plug-in, that does not resolve, is missing in the
test instance without a dialog. While `start_launch` or `stop_launch` waits, the server answers no
other call.

**After a change** of a plug-in of the test instance: `get_problems` builds it, `stop_launch` and
`start_launch` restart the test instance, then the UI tools check the change. In debug mode
(`mode: debug`), hot code replace takes changed method bodies over at the build, without a restart;
`list_launches` shows the result with its time, e.g. `hot code replace: succeeded at 10:15:02`; it
may belong to an earlier build, so restart the test instance to test a change. A change, that the
virtual machine cannot replace, e.g. a new super class or interface, fails, and JDT shows the dialog
*Hot Code Replace Failed* in the RDi, in which you work: close it and restart the test instance.
*Window > Preferences > Java > Debug*, group *Hot Code Replace*, turns this dialog and the one about
obsolete methods off: *Show error when hot code replace fails*, *Show error when hot code replace is
not supported*, *Show error when obsolete methods remain after hot code replace*.

A thread of the test instance, that stops at a breakpoint, can block the UI tools; `list_launches`
shows *stopped in the debugger*, and `stop_launch` ends it with *Terminate*. In run mode RDi asks in
a dialog, whether to debug instead, if the workspace contains breakpoints and *Window >
Preferences > Run/Debug > Launching > Launch in debug mode when workspace contains breakpoints* is
set to *Prompt*.

At its start RDi 9.6 usually logs, that the workspace exited with unsaved changes in the previous
session, also after `stop_launch` closed it cleanly; [`ui_error_log`](#ui_error_log) shows it as a
warning, but it is no error.

| Error | Meaning |
|---|---|
| `... is a launch configuration of the type ...` | `start_launch` starts only *Eclipse Applications* and *JUnit Plug-in Tests* |
| `... asks for a value at the start ...` or `... asks, whether its workspace shall be cleared ...` | start it by hand, or turn the question off in the launch configuration |
| `Projects of the launch have errors, ...` | fix them; `get_problems` shows them |
| `Files of the launch have unsaved changes in an editor, ...` | save them in the RDi, in which you work |
| `... runs already. ...` | stop the running launch with `stop_launch` first |
| `Port 39196 of ... is in use by another process. ...` | another program, e.g. a test instance started by hand with another workspace, has the port; the agent stops it with `stop_launch` only, if it started it, otherwise it asks you to end it |
| `... uses the workspace ..., which another process has locked. ...` | another instance runs with this workspace, e.g. a JUnit Plug-in Test with the same workspace; the agent stops it with `stop_launch` only, if it started it, otherwise it asks you to end it |
| `RDi is probably waiting for an answer in a dialog: ...`, `A start of ... is still waiting ...` or `The start of ... still waits ...` | RDi shows a dialog for the start; answer it in the RDi, in which you work |
| `RDi did not start ... (a dialog cancelled?).` | a dialog for the start was cancelled |
| `The process of ... ended with exit code ...` | the launch ended during its start; the view *Console* shows its output, the file `.metadata/.log` of its workspace its errors |
| `... runs, but port ... did not answer within ...` | its server is turned off in its workspace (`iagentbridge.serverEnabled`), or it starts slowly; the launch keeps running |
| `Unsaved changes in the test instance: ...` | save or revert them in the test instance, or use `force: true` |
| `Several test instances with the UI tools run: ... Give 'name'.` | `stop_launch` needs `name` |
| `... Its process still runs 10 s later; ...` | *Terminate* did not end the process; the view *Debug* of RDi shows it |

## Preferences

*Window > Preferences > iAgentBridge*. The preferences are stored in the workspace, so every RDi
version with a workspace of its own can use its own port.

| Preference | Default | Content |
|---|---|---|
| *Start the server when RDi starts* | on | starts the server automatically, when RDi starts |
| *Port* | `39096` for RDi 9.6, `39098` for 9.8, `39099` for 9.9 | port of the server on `127.0.0.1`; every RDi instance needs a port of its own |

The default port depends on the version of RDi, so that RDi 9.6, 9.8 and 9.9 can run their servers
at the same time. It matches the suggested name of the server in Claude Code, e.g. `rdi098` and
port `39098`.

*Apply* restarts a running server, if its port changed. The check box neither starts nor stops the
server: it only tells, whether RDi starts it. The group *Connection* shows:

* **Status**: a green circle and the address of the running server, a gray circle and *Stopped*,
  or a red circle and the error of the last start, e.g. *Port 39098 is in use*, when another RDi
  instance uses the port already. *Start* saves the settings and starts the server now, e.g. after
  the port has become free or has been changed; it is active only while the server does not run.
* **Token**: the token file `%USERPROFILE%\.iagentbridge\token`. The plug-in creates it with a
  random token at the first start; all RDi instances of the user share it. *New Token* replaces
  the token; register the clients again afterwards.
* **Command for Claude Code**: the command of the quick start, with the port of this RDi. *Copy*
  copies it to the clipboard. If the system property `iagentbridge.serverName` has an invalid
  value, the field shows the error instead of a command.

With the optional feature *iAgentBridge UI*, the page *iAgentBridge > UI tools* sets, where the
dialogs, that an action of the [UI tools](#ui-tools) opens in the test instance, lie, how the
[marks](#marks) of an image look, and the color of its active title bar:

| Preference | Default | Content |
|---|---|---|
| *Dialogs, that an action opens in the test instance* | *In the background* | *In the background*: they are put behind all other windows and flicker briefly, if they came on top. *In the foreground*: they stay, where Windows puts them, e.g. on top of the other windows, when the test instance runs in the debugger |
| *Marks of images*: *Color* | red (`255,0,0`) | color of a frame, that names none |
| *Marks of images*: *Line width (pixels)* | 2 | 1 to 10 |
| *Marks of images*: *Radius of the corners (pixels)* | 10 | 0 to 50 |
| *Marks of images*: *Space around the text or control (pixels)* | 3 | 0 to 50 |
| *Marks of images*: *Preview* (button below the numbers) | off | not stored: pressed, it frames the group of the dialogs and the text of its note with the values of the fields, also before *Apply*; goes off, when another page is shown. A control, that the page shows only partly, gets no frame; over the border and the arrows of a spinner and over a scroll bar the line is missing |
| *Title bar of images*: *Own color of the active title bar* | on | on: an image of a shell with `titleBar: active`, the default, that names no `titleBarColor`, gets the color below; off: the title bar stays as before, without the tint of Windows 11, white with the default settings of Windows; needs RDi 9.8 or later: in RDi 9.6 both fields of the title bar are disabled, and the group says *Not available in this RDi.* |
| *Title bar of images*: *Color* | light blue gray (`238,244,249`, `#EEF4F9`) | the color of the title bar; enabled by the check box above |

Set them in the RDi, in which you work: it passes them to the test instance with every call of a
UI tool. In the test instance they apply only to calls on its own port. The values of the marks
and the color of the title bar apply to new images: a script keeps the values, with which it was
recorded.

## System properties

System properties override the preferences, e.g. in `eclipse.ini` after `-vmargs` or in the VM
arguments of a launch configuration:

| Property | Content |
|---|---|
| `iagentbridge.port` | port of the server; the preference page shows it and disables the field *Port* |
| `iagentbridge.serverEnabled` | `true` or `false`: whether RDi starts the server, instead of the preference *Start the server when RDi starts*; the preference page shows it and disables the check box. *Start* starts the server all the same |
| `iagentbridge.token` | token, that the client must send as `Authorization: Bearer <token>`, instead of the token file |
| `iagentbridge.serverName` | name of the server in the command for Claude Code on the preference page, instead of the name derived from the version of RDi, e.g. `rdi096test` in a test instance; letters, digits, `_` and `-` |
| `iagentbridge.uiTools` | `true`: this RDi is a test instance, that executes the UI tools of the feature *iAgentBridge UI*; without it, they are forwarded to such a test instance |
| `iagentbridge.uiScripts.screenshots` | `true`: the [JUnit runner of the scripts](#scripts-as-junit-tests) runs their steps of `ui_screenshot` and writes the images |

## Test instances

A test instance started from the workspace (*Run As > Eclipse Application*) starts a server, too,
if the plug-in is part of the launch configuration. Without a port of its own the instance, that
starts first, gets the port, and the other one shows the error on the preference page and in the
view *Error Log*. So give the launch configuration of a test instance these VM arguments:

* `-Diagentbridge.port=...`, a port of its own, e.g. `39196`, `39198` and `39199` for RDi 9.6, 9.8
  and 9.9 like the launch configurations of iAgentBridge;
* `-Diagentbridge.uiTools=true`, so that the test instance executes the [UI tools](#ui-tools);
* `-Diagentbridge.serverName=...`, e.g. `rdi096test`, so that its preference page does not suggest
  the name of the RDi, in which you work.

*Use @argfile* must stay off: with it, the arguments go into a file, and the command line of the
process has no `-Diagentbridge...`, so that the RDi, in which you work, does not find the test
instance. A launch configuration, that needs no server, e.g. a *JUnit Plug-in Test*, that
`run_tests` starts, gets `-Diagentbridge.serverEnabled=false`, or the plug-in is removed from it.

The launch configurations *iAgentBridge Images 9.8 (en)* and *(de)*, the same for RDi 9.6 and 9.9,
in the projects *iAgentBridge Launches (RDi 9.6)*, *(RDi 9.8)* and *(RDi 9.9)* of the [repository of
iAgentBridge](https://github.com/tools-400/iagentbridge-plugin/tree/main/eclipse), are for [images
for the documentation](#images-for-the-documentation): copies of *iAgentBridge (en)* and *(de)* with
a workspace of their own, `runtime-iagentbridge-images-en` or `-de`, that is cleared at every start
without a question. So every image begins in the same state, e.g. a dialog of the preferences
without the pages, that it showed last. The version of RDi is in the name, because an image of RDi
9.6 looks different from one of RDi 9.8.

The test instance needs no entry in Claude Code. The RDi, in which you work, finds it among its
running launches of the type *Eclipse Application*: by `-Diagentbridge.uiTools=true` in the command
line of the process, which also gives the port and, if set, the token. Only one such test instance
may run at a time. An agent starts and stops it with `start_launch` and `stop_launch`,
see [Start and stop the test instance](#start-and-stop-the-test-instance).

## Security

* The server listens on the loopback address `127.0.0.1` only. Other computers cannot reach it.
* Every request must carry the token. It protects against other users of the computer and against
  web pages, not against programs, that run under your user account: they can read the token file
  and the entry of the server in `~/.claude.json`, which holds the token, too. Keep the token file
  private.
* Requests of web pages of other hosts are rejected (`Origin` header), so that a web page in a
  browser cannot call the server.
* The UI tools read and operate only a test instance with `-Diagentbridge.uiTools=true`, never the
  RDi, in which you work. They return password fields without value and never type into them;
  sign on to the IBM i in the test instance yourself. A click in the test instance can run commands
  on the IBM i like a click of yours: give the test instance a workspace of its own and connections
  to test systems and test libraries only.
* `start_launch` starts only launch configurations of the types *Eclipse Application* and *JUnit
  Plug-in Test* of the workspace, no other programs, and `stop_launch` ends only these. A test
  instance closes without saving; with unsaved changes `ui_close` rejects, and `stop_launch` too,
  unless `force` is `true`.
* `ui_error_log` returns the error log of the test instance, which may contain paths, host names
  and user profiles.
* Scripts of `ui_journal` and images of `ui_screenshot` contain, what the test instance shows and
  what the agent typed, e.g. host names, libraries and user profiles: check them, before you share
  or commit them.
