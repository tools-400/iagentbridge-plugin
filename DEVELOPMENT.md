# iAgentBridge – Developer notes

How the plug-in works, how to add a tool, how to run the tests and how it is translated. For its
use, see the [help](https://tools-400.github.io/iagentbridge/help/), for its installation
[README.md](README.md), for plug-ins, that add tools, [EXTENDING.md](EXTENDING.md).

## Setup

* Clone the repository into the RDi workspace and import the projects of the folders `eclipse`
  and `build`, of `iAgentBridge Launches (RDi 9.x)` only the project of the running RDi and
  `iAgentBridge UI SWTBot Tests` only in an RDi with SWTBot. The target platform is the running
  platform (RDi).
* Projects:
  * `eclipse/iAgentBridge Core Plugin` (`de.tools400.iagentbridge.core.plugin`) is the plug-in,
    with `eclipse/iAgentBridge Core Feature` the feature.
  * `eclipse/iAgentBridge JUnit` (`de.tools400.iagentbridge.junit`) is a fragment with the unit
    tests.
  * `eclipse/iAgentBridge UI Plugin` (`de.tools400.iagentbridge.ui.plugin`) is the optional plug-in
    with the UI tools, with `eclipse/iAgentBridge UI Feature`, which requires the core feature of
    the same or a newer version, and the fragment `eclipse/iAgentBridge UI JUnit`
    (`de.tools400.iagentbridge.ui.junit`).
  * `eclipse/iAgentBridge UI Test Runner` (`de.tools400.iagentbridge.ui.testrunner`) is the JUnit
    runner of the scripts of the UI tools, part of the feature `iAgentBridge UI`.
  * `eclipse/iAgentBridge UI Tests` (`de.tools400.iagentbridge.ui.tests`, not shipped) is the UI
    test project of iAgentBridge: the folder `ui-scripts` holds its scripts, `UiScriptsTest` plays
    them with the runner. Its view `DragDropFixtureView` (*Drag and Drop Fixture*) is the target of
    the script `drag-drop-de.json` of `ui_drop`; the launch configurations of the test instances do
    not have this bundle.
  * `eclipse/iAgentBridge UI SWTBot Tests` (`de.tools400.iagentbridge.ui.swtbot.tests`, not
    shipped) holds the SWTBot tests: `PreferencesUiToolsTest`, the flow of the script of
    `iAgentBridge UI Tests` as code of `ui_journal` with `format: swtbot`, and `PartScopesTest`,
    which compares the resolver of `ui_replay` with SWTBot in views, an editor and the tool bar of a
    view. It needs SWTBot 3.1.0 in RDi, see [SWTBot
    tests](https://tools-400.github.io/iagentbridge/help/html/tutorials/swtbot_test.html); the
    other projects do not. Its tests run in RDi 9.6, 9.8 and 9.9.
  * `eclipse/iAgentBridge Help Plugin` (`de.tools400.iagentbridge.help`) is the help in RDi, with
    `eclipse/iAgentBridge Help Feature` the feature: the English pages in `html/` and `toc/`, the
    German ones in `nl/de/html/` and `nl/de/toc/`, and in `image-scripts/` the scripts of the images
    of the pages.
  * `eclipse/iAgentBridge Update Site`: *Build All* in `site.xml`.
  * `build/iAgentBridge Build`: the release script.
  * `build/iAgentBridge Homepage`: the source of the home page.
* To install the plug-in from the sources into the running RDi, choose *File > Export... > Plug-in
  Development > Deployable plug-ins and fragments*, select `de.tools400.iagentbridge.core.plugin`,
  for the UI tools also `de.tools400.iagentbridge.ui.plugin`, for the help
  `de.tools400.iagentbridge.help`, and the destination *Install into host*, then restart RDi.
* Java 8 byte code, so that the plug-in runs in RDi 9.6.
* The plug-in uses internal classes of JDT (`CleanUpRefactoring`, `JavaPlugin`,
  `CodeFormatCleanUp`, `CleanUpConstants`), which are the only way to run Clean Up and Format like
  the menu. RDi shows *Discouraged access* warnings for them.
* The HTTP server is `com.sun.net.httpserver` of the JRE. The execution environment JavaSE-1.8
  does not export it, so the project settings report the access as a warning instead of an error.
  At runtime Equinox loads it from the JRE, because the Eclipse launcher enables
  `osgi.compatibility.bootdelegation` by default.
* Launch configurations: one project per RDi version, `eclipse/iAgentBridge Launches (RDi 9.6)`,
  `(RDi 9.8)` and `(RDi 9.9)`. Each project has:
  * `iAgentBridge (de)` and `(en)`, the test instances in German and English. They derive from the
    launch configurations of IFS Projects: the bundles of iAgentBridge and
    `-Diagentbridge.port=39196`, `39198` or `39199` are added, so that a test instance does not take
    the port of the RDi it was started from. Every plug-in has ports of its own, so that test
    instances of different plug-ins run at the same time: iRPGFormatter `393xx`, iRPGUnit `394xx`,
    IFS Projects `395xx`, iSphere `396xx`, JCRCMDS `397xx`, Rapid Fire `398xx`, Perspective
    Transfer `399xx` and Markdown Editor `400xx`, `xx` being `96`, `98` or `99` like the version of
    RDi. `392xx` stays free: the help uses `39298` for a second RDi.
    All three versions start the same plug-ins of the
    workspace, without JCRCMDS, Remove Color Codes, Open Closed Projects and the iSphere plug-ins
    Ant, Compare Filters, Development Tools, RCP and Standalone. *Add new workspace plug-ins to this
    launch configuration automatically* is off: add a new plug-in project by hand to every launch
    configuration. They contain the plug-ins of iRPGFormatter and its plug-in
    `iRPGFormatter iAgentBridge Plugin` (repository `irpgformatter-plugin`), so that a test instance
    offers the tool `format_rpg`, too, and the plug-ins `IFS Projects iAgentBridge Plugin` and
    `IFS Projects iAgentBridge Help Plugin` (repository `ifs-projects-plugin`) with the tools
    `ifs_projects_compile` and `ifs_projects_check_syntax` and their help. They set
    `-Diagentbridge.uiTools=true` and `-Diagentbridge.serverName=rdi096test` (`rdi098test`,
    `rdi099test`), and *Use @argfile* is off in them, see [Letting the Agent Test a
    Dialog](https://tools-400.github.io/iagentbridge/help/html/gettingstarted/test_dialog.html).
  * `iAgentBridge UI Tests (de)`, a *JUnit Plug-in Test* of `UiScriptsTest` with the plug-ins of
    `iAgentBridge (de)` plus the runner and the UI test project, which clears its workspace and its
    configuration area at every run, see [Running Scripts as JUnit Tests without an
    Agent](https://tools-400.github.io/iagentbridge/help/html/tutorials/script_junit.html).
  * `iAgentBridge UI SWTBot Tests (de)`: the same with all tests of the SWTBot test project instead
    of the runner and the UI test project, see [SWTBot
    tests](https://tools-400.github.io/iagentbridge/help/html/tutorials/swtbot_test.html).
  * `iAgentBridge Images 9.6 (en)` and `(de)` (`9.8`, `9.9`) for images for the documentation:
    copies of `iAgentBridge (en)` and `(de)`, see [Creating Images for the
    Documentation](https://tools-400.github.io/iagentbridge/help/html/tutorials/doc_images.html). The
    scripts of the images of the help lie in `image-scripts/` of `iAgentBridge Help Plugin`. Only
    `org.eclipse.ltk.ui.refactoring` has *Auto-Start* `true`, because its lazy activation changed an
    image; all other bundles stay on `default`, without *Default Auto-Start*. With the auto-start of
    all bundles RDi 9.8 hangs at the start: an activator of the start level calls
    `Display.syncExec()`, while the main thread, which is the UI thread, waits for the start level.
* Release: `build/iAgentBridge Build/build/build.xml` (same script as IFS Projects, iRPGFormatter,
  iRPGUnit, iSphere, JCRCMDS and Rapid Fire, settings in `build.properties`: with the manual and
  the help, without the Eclipse Marketplace). Update site and home page go to `docs/` of the
  repository `iagentbridge` (GitHub Pages).

## Architecture

Packages of `iAgentBridge Core Plugin`:

| Package | Content |
|---|---|
| `de.tools400.iagentbridge` | `IAgentBridgePlugin` (activator, starts, stops and restarts the server), `IAgentBridgeStartup` (`org.eclipse.ui.startup`), `ServerSettings` (port and token), `TokenFilePath` (the path of the token file, as the preference page and the command for Claude Code name it), `ClientCommands` (command for Claude Code), `ToolCollection` (the tools and the instructions of the server), `ContributedTools` (the tools and the instructions of other plug-ins), `Messages` |
| `de.tools400.iagentbridge.mcp` | the protocol: `McpHttpServer`, `McpDispatcher`, `McpResponse`, `IMcpErrorLog`, `IMcpTool`, `McpToolResult`, `ToolArguments`, and `ToolJobs` (runs a job and waits for it); exported for the tools of other plug-ins |
| `de.tools400.iagentbridge.tools` | the tools: `CleanProjectsTool`, `CleanUpTool`, `CloseProjectsTool`, `FormatJavaTool`, `GetProblemsTool`, `ImportProjectsTool`, `OpenProjectsTool`, `RunTestsTool`, `WorkspaceInfoTool` and their helpers, e.g. `WorkspaceFiles` (file of the workspace for a path of the client, unsaved changes), `WorkspaceProjects` (projects and the projects, that they reference), `WorkspaceJobs` (runs an operation on the resources in a job and waits for it), `CleanUpRun` (the run of `clean_up` and `format_java`), `CleanUpProfiles` (which clean-up profile applies to a project), `CleanUpProfileNames` (the text, that names that profile), `FormatterProfiles` and `FormatterProfileNames` (the same for the formatter profile), `ProfileNames` (the rule of both), `ProjectProblems` (refresh, clean, build and markers of `get_problems` and `clean_projects`), `ProjectStates` (the projects and the job result of `open_projects` and `close_projects`), `ProjectReport` (result per project of `import_projects`, `open_projects` and `close_projects`), `ProjectStateReport` (the result of `open_projects` and `close_projects`), `ProjectEditors` (closes the editors of projects), `JsonTexts` (the JSON texts of the tools), `StatusMessages`, `ProblemReport` (result of `get_problems`), `ProjectDirectories` (search of `import_projects`), `ImportReport` (result of `import_projects`), `TestRun` (test run and listeners of `run_tests`), `LaunchStart` (the launch of `run_tests`, given up at the timeout), `TestRunReport` (result of `run_tests`) and `RunTestsArguments` (arguments and input schema of `run_tests`) |
| `de.tools400.iagentbridge.preferences` | `Preferences` and their defaults |
| `de.tools400.iagentbridge.preferencepages` | `IAgentBridgePreferencePage` |

`ServerSettings`, `TokenFilePath`, `ClientCommands`, `ToolCollection`, `CleanUpProfileNames`,
`FormatterProfileNames`, `ProfileNames`, `JsonTexts`, `ProblemReport`, `ProjectDirectories`,
`ImportReport`, `ProjectReport`, `ProjectStateReport`, `TestRunReport`, `RunTestsArguments` and the
package `mcp` except `ToolJobs` have no Eclipse dependencies, so that the tests run outside of
RDi. Gson is imported with `Import-Package` from RDi (2.2.4 and 2.8.2 in RDi 9.6), so the code
uses only the API of Gson 2.2.4, e.g. `new JsonParser().parse(...)`. The UI plug-in imports
`org.objectweb.asm` optionally (5.0.1 in RDi 9.6, 9.2 in 9.8, 9.9.1 in 9.9), so its code uses only
the API of ASM 5, see *Native dialogs, that iAgentBridge answers* in [UI tools](#ui-tools).

Packages of `iAgentBridge UI Plugin`, see [UI tools](#ui-tools),
[Launch tools](#launch-tools) and [Build tools](#build-tools):

| Package | Content |
|---|---|
| `de.tools400.iagentbridge.ui.tools` | `AbstractUiTool` (executes in a test instance or forwards), `UiSnapshotTool`, `UiScreenshotTool`, `Snapshots`, `AbstractActionTool` (the flow of an action), `UiClickTool`, `UiTypeTool`, `UiSelectTool`, `UiCheckTool`, `UiResizeTool`, `UiDropTool`, `UiMenuTool`, `UiKeyTool`, `UiCommandTool`, `UiWaitTool`, `UiLpexTool`, `UiErrorLogTool`, `UiBundlesTool`, `UiCloseTool`, `UiExpectTool`, `UiJournalTool`, `UiReplayTool` and `ReplayEnvironment` (a step of a script in the test instance), `UiFileDialogTool` (the answers for the next file and directory dialogs), `UiMessageBoxTool` (the answers for the next message boxes), `UiScriptPlayer` (the scripts for the JUnit runner; the package is exported to the runner only, `x-friends`), `UiArguments`, `ScreenshotFiles`, `ImageDataScaler` and `ImageScaler` (scale a screenshot down), `RseConnections` (the connections for the isolation of `ui_replay`); `UiGuideTool` (the topics of the guide, without a test instance); the tools of the RDi, in which the developer works: `StartLaunchTool`, `StopLaunchTool`, `ListLaunchesTool`, `CheckLaunchTool` and `LaunchToolSupport`, `RunAntTool`, `BuildSiteTool` and `BuildToolSupport` |
| `de.tools400.iagentbridge.ui.launches` | for these tools: `Launches` (launch configurations and launches), `LaunchInfo` and `RunningLaunch` (without Eclipse types), `StartChecks` and `LaunchProblems` (checks before the start), `LaunchStarter` (the start in a job), `PortProbe`, `Identity` (who answers at a port), `WorkspaceLock`, `StopDecision` (how to end a launch), `CloseResult` (the result of `ui_close`), `HotCodeReplace`; for `check_launch`: `LaunchConfigurationRules` (the rules), `CheckedLaunch` (what they read), `JavaVersions` and `BundleCatalog` (without Eclipse types), `LaunchFacts` (reads a configuration) and `PdeBundleCatalog` (the bundles of PDE) |
| `de.tools400.iagentbridge.ui.builds` | for `run_ant` and `build_site`: `AntConfigurations` (the Ant launch configurations), `AntRun` (a run and how it ended), `AntOutput` (the output in the result), `SiteContents` (the features of a `site.xml` and their plug-ins), `SiteUnit` (a feature or plug-in with its version), `SiteFolder` (the files, that a build wrote), `SiteBuild` (the job of *Build Site*), `CompileErrorTexts` (the texts of the compiler in a class with an error) |
| `de.tools400.iagentbridge.ui.preferences` | `UiPreferences`, `UiToolsPreferencePage` (page *iAgentBridge > UI tools*), `SpinnerFieldEditor` (a field editor with a spinner, which JFace does not have); its texts in `de.tools400.iagentbridge.ui.Messages` |
| `de.tools400.iagentbridge.ui.forwarding` | `TestInstanceFinder` (the test instance among the launches), `Forwarding` (which test instance, which token), `ForwardingClient` (HTTP), `ForwardedResult` (JSON-RPC response to `McpToolResult`), `TestInstance`, `CommandLine`, `TokenFile` |
| `de.tools400.iagentbridge.ui.swt` | `UiThread` (code in the UI thread with a timeout), `WidgetRefs`, `ShellPicker`, `NativeDialogs`, `WidgetModelBuilder` (widgets to the model), `WorkbenchStateBuilder`, `ShellPainter` (image of a shell); for the images `WindowPainter` (image of a window with its title bar), `ImagePixels`, `ComboArea`, `MarkTarget` (the widget and the area of a mark), `MarkPainter` (the frames of the marks), `MarkPreview` (the preview of the marks on the page *UI tools*), `RenderingReader` (what the look of an image depends on) and `ImageWidgets` (the areas of the widgets of an image); for the actions `ActionTarget` (the widget and its checks), `ShellLock`, `WidgetEvents`, `KeyEvents`, `MenuWalker`, `ViewMenus` (the view menu of a view without its native menu), `NativeMenus` (the native popup menu, that is open on the screen), `ItemFinder`, `ForegroundGuard`, `ListenerFailures`, `LpexEdits`, `SashMover` (the weights of a `SashForm`), `DragAndDrop` (a drag and drop in process with the events of SWT under Windows), `DndEvents` (the package private `DNDEvent` by reflection) and `DndData` (the data of a drop through the `IDataObject` of the source, like `DropTarget.Drop`); for the locators `ScopeScanner` (the widgets of a scope like SWTBot) and `AbstractScopeFinder` with `WorkbenchScopeFinder` (views, editors, the workbench) and `ShellScopeFinder` (the shell only); for `ui_close` and `ui_replay` `OpenDialogs`, for the isolation of `ui_replay` `RememberedDialogState`; for `ui_file_dialog` and `ui_message_box` `DialogWeaver` (the weaving hook of `FileDialog`, `DirectoryDialog` and `MessageBox`), `DialogClassRewriter` (their change with ASM), `DialogAnswerFunction` (the function, that answers a dialog or a message box) and `MessageBoxes` (the buttons and the icon of a message box from its style, as its `open()` shows them); the exceptions `ActionRejectedException` (an action is not possible, nothing was done), `ListenerFailedException` (a listener of an action failed) and `UiThreadBusyException` (the UI thread did not run a request in time) |
| `de.tools400.iagentbridge.ui.model` | without SWT types: the snapshot (`WidgetNode`, `WorkbenchState`, `SnapshotWriter`, `Mnemonics`), the locators (`LocatorBuilder`, `ScopeEntry`, `Scope`), the actions (`Deadline`, `Journal`, `JournalEntry`, `JournalTarget`, `PendingFailures`, `KeyParser`, `KeyStroke`, `ItemPath`, `WaitCondition`, `LpexLines`), the checks (`Expectation`), the weights of a `SashForm` (`SashWeights`), the operations of a drag and drop (`DropOperations`), the scripts (`UiScript`, `JournalExport`, `ReplayStep`, `ReplayRunner`, `ClosedDialogs`, `WorkspaceObjects`), the SWTBot code (`SwtBotCode`), the images (`WindowImage`, `MarkArea`, `MarkStyle`, `PixelRect`, `ImageLanguage`, `Rendering`, `ImageComparison`, `StableImage`), the fields of numbers (`WholeNumber`) and the error log (`ErrorLogEntry`, `ErrorLogParser`, `ErrorLogReport`), the answers of `ui_file_dialog` (`DialogAnswers`) and of `ui_message_box` (`MessageBoxAnswers`), the names of the tools (`UiToolNames`), the texts for a name of several launch configurations or launches (`LaunchNames`), the bundles of a test instance, that did not resolve (`BundleStates`), the files with a time in their name (`TimestampedFiles`), and `Hints`, that several error texts share |

The package `de.tools400.iagentbridge.ui.testrunner` of `iAgentBridge UI Test Runner` holds
`UiScriptRunner` (a `ParentRunner` of JUnit 4) and the annotation `UiScriptFolder`. The UI plug-in
exports the packages `model` and `swt` to the SWTBot test project only (`x-friends`), for
`PartScopesTest`.

The packages `model` and `forwarding` except `TestInstanceFinder`, the classes `LaunchInfo`,
`RunningLaunch`, `StartChecks`, `StopDecision`, `CloseResult`, `PortProbe`, `Identity` and
`WorkspaceLock` of `launches`, `AntOutput`, `SiteContents`, `SiteUnit` and `SiteFolder` of
`builds`, and `UiArguments`, `ScreenshotFiles` and `ImageScaler` have no
Eclipse dependencies, so that the tests run outside of RDi; so has `UiThread.act()`, which takes the
UI thread as an `Executor`. The package `tools` uses `swt`, `launches` and `builds`, not the
other way round.

### Protocol

* Transport *Streamable HTTP*: one endpoint `/mcp`, `POST` only. Every request gets a single
  `application/json` response, notifications and responses of the client get `202 Accepted`.
  There are no SSE streams and no sessions; `GET` and `DELETE` get `405 Method Not Allowed`.
* A batch (JSON array, protocol version 2025-03-26) gets the responses to its requests as an array.
* An invalid message, whose `id` is not known (no JSON, an `id`, that is no string or number, or
  no `id` at all, e.g. a notification with a wrong `jsonrpc`), gets `400 Bad Request` and a
  JSON-RPC error without `id`, as the MCP schema demands, not `"id": null`. An invalid message with
  a valid `id` (e.g. a wrong `jsonrpc` or no `method`) gets the error with this `id` and `200`, like
  any request. A batch gets the `400`, when it is empty or none of its responses has an `id`.
  `McpResponse.isRejected()` tells `McpHttpServer` to send the `400`.
* Checks in this order: path (`404`), `Origin` header (`403`), token (`401`), method (`405`),
  size of the request (`413`), header `MCP-Protocol-Version` (`400` with a JSON-RPC error, if it
  names a version, that is not in `SUPPORTED_PROTOCOL_VERSIONS`). The header is not checked for
  `initialize`, which negotiates the version, and a request without it is accepted (the server then
  assumes 2025-03-26).
* The `401` carries `WWW-Authenticate: Bearer realm="iagentbridge"`, as HTTP demands, and
  `error="invalid_token"`, if the client sent a wrong bearer token. It names no `resource_metadata`:
  the token is a scheme of its own, not the OAuth of the MCP authorization.
* `McpDispatcher` handles `initialize`, `ping`, `tools/list` and `tools/call`. It returns the
  protocol version, that the client asks for, if it is in `SUPPORTED_PROTOCOL_VERSIONS`, otherwise
  `LATEST_PROTOCOL_VERSION`. Claude Code first sends `server/discover` with the header
  `MCP-Protocol-Version: 2026-07-28`, gets the `400` of the header check (without the header it
  would get `-32601 Method not found`) and then sends `initialize` without the header.
* An `IllegalArgumentException` of a tool is returned as a tool error with its message, any other
  exception with its class names and messages; such an exception is also written to the error log
  of RDi with its stack trace. `arguments`, that are no object, give `-32602 Invalid params`. An
  exception outside of `execute()`, e.g. of `getDescription()` during `tools/list`, gives
  `-32603 Internal error` and is written to the error log as well. The error log is an
  `IMcpErrorLog`, which `IAgentBridgePlugin` passes to `McpDispatcher`.
* Every request has a thread (`Executors.newCachedThreadPool`). The number has no limit: calls, that
  wait for another one, would use up a limited pool, and then also `list_launches` would wait.
* `ExclusiveCalls` lets the tools run one after the other in the order of their calls, unless
  `IMcpTool.isConcurrent()` is `true`: a tool never works with a workspace, that another one changes.
  While `run_tests` waits for the tests, the other exclusive tools wait. The lock is static, one per
  RDi: *New Token* starts a new server with new tools, while a call of the old one may still end, and
  `start_launch` of the UI plug-in runs its checks and the start under the same lock. Concurrent are
  `workspace_info`, `list_launches`, `start_launch`, `stop_launch`, `ui_guide` and, in the RDi, that
  forwards, the other UI tools; in a test instance these run one after the other.
* `stop()` interrupts the calls, that run or wait. An `InterruptedException` is no error of the tool:
  `McpDispatcher` does not write it to the error log. It does not interrupt the thread again: Java
  closes a connection, to which an interrupted thread writes, and a client of a server, that still
  runs, would get no answer.
* A concurrent tool sees the workspace, while another one changes it. While a project opens or
  closes, `isOpen()` is `true`, but `hasNature()` fails: `workspace_info` lists it as closed.

### Settings

* The preferences (`serverEnabled`, `port`) are stored in the instance scope, i.e. per workspace.
* The default of `port` is `ServerSettings.defaultPort()` of the version of RDi (the version of the
  bundle, that defines the product): 39000 + 10 × major + minor, e.g. 39096 for 9.6.13, the same
  rule as the server name `rdi096` of `ClientCommands`. Without a known version it is 39096.
* `ServerSettings` takes the port of the system property `iagentbridge.port`, if it is set, else
  the one of the preferences, and the token of `iagentbridge.token` or else of the token file.
* The preference page and the command for Claude Code name the token file by the home directory
  of the shell (`ServerSettings.getTokenFilePath()`, `TokenFilePath`), so that they and the images
  of the help show no user name: on Windows `%USERPROFILE%\.iagentbridge\token` and
  `"$env:USERPROFILE\.iagentbridge\token"`, on Linux and macOS `~/.iagentbridge/token` and
  `"$HOME/.iagentbridge/token"`. Only if `user.home` is not the directory of the environment
  variable `USERPROFILE` (Windows) or `HOME` (Linux and macOS), e.g. with `-Duser.home`, they show
  the full path, in the command in single quotes.
* `serverEnabled` is read only by `IAgentBridgeStartup` (`startServer()`), through
  `ServerSettings.isServerEnabled()`: the system property `iagentbridge.serverEnabled` (`true` or
  `false`) overrides it, any other value is an error of the start. *Apply* on the
  preference page restarts a running server, if its port changed; *Start* saves and calls
  `startServerNow()`, which ignores `serverEnabled`. There is no stop: a server runs until RDi
  ends. *New Token* writes a new token and restarts a running server. In a test instance with the UI
  tools (`iagentbridge.uiTools`, `ServerSettings.isTestInstance()`) it only shows a message: the
  token file is that of the RDi of the developer.

### Clean Up

`CleanUpTool` does what *Source > Clean Up* does with the configured profiles:
`CleanUpRefactoring` with `setUseOptionsFromProfile(true)` and all clean-ups of the registry of
JDT, run by `PerformRefactoringOperation` in `IWorkspace.run()` with the scheduling rule of the
refactoring. Each file is refreshed from disk before, and its content is compared after Clean Up.

JDT takes the options from the project, if its settings have the key `cleanup_profile`, otherwise
from the profile of the workspace (`CleanUpPreferenceUtil.loadOptions`). `CleanUpProfileNames`
describes the profile with the same rule. `CleanUpPreferenceUtil.hasSettingsInScope` is no help
here: it checks the keys of the save actions (`sp_...`).

`CleanUpRun` holds the run, which `CleanUpTool` and `FormatJavaTool` share: the checks of the
files, the refactoring and the comparison of the contents.

### Format

*Source > Format* on files of the *Package Explorer* is `FormatAllAction`, which delegates to
`MultiFormatAction`, a `CleanUpAction`: it runs `CleanUpRefactoring` with one
`CodeFormatCleanUp`, whose options contain only `cleanup.format_source_code = true`, and with
`setUseOptionsFromProfile(false)`, so that the clean-up keeps these options. `FormatJavaTool` does
the same through `CleanUpRun`. The formatter takes the options of the Java project, i.e. those of
the project settings or else those of the workspace. `FormatterProfileNames` names the profile with
the key `formatter_profile` of `org.eclipse.jdt.ui` like `CleanUpProfileNames`. A project with
formatter options (`org.eclipse.jdt.core.formatter.*`) of its own, but without that key, uses its
options all the same; the property page *Java Code Style > Formatter* shows *Enable project specific
settings* and the profile *Unmanaged profile*, and the tool says `Unmanaged profile (project
settings)` (in RDi 9.6 for a project with formatter options only in `org.eclipse.jdt.core.prefs`, as
some projects of iSphere have them). The built-in profiles have the IDs
`org.eclipse.jdt.ui.default.eclipse_profile` (the default), `org.eclipse.jdt.ui.default.sun_profile`
and `org.eclipse.jdt.ui.default_profile`.

### Problems

`GetProblemsTool` runs two jobs with the rule of the workspace root, one after the other; the thread
of the call waits for each with `join()` (`WorkspaceJobs`, `ToolJobs`). The view *Progress* shows
them, and the user can cancel them; then the tool fails. A job, that is cancelled before it runs,
e.g. while it waits for its rule, has no result (`JobManager.cancel()` sets none); `ToolJobs`
returns `CANCEL_STATUS` instead. When the thread of the server is interrupted, because the server
stops, e.g. after *New Token*, `ToolJobs` cancels the job. A job, that ends with an error, e.g.
because a builder throws an exception, opens no dialog in RDi
(`IProgressConstants.NO_IMMEDIATE_ERROR_PROMPT_PROPERTY`). The tool names the error in `warnings`
and returns the problems all the same, because the build goes on with the other builders and
projects. The warning contains the messages of all children of the status, because the message of
the status itself (*Errors occurred during the build.*) names no reason. `Job.create()` returns a
plain status, whose exception is the `CoreException` of the operation with these children.

1. The first job refreshes the projects and all open projects, that they reference directly or
   indirectly (`IProject.getReferencedProjects()`, which contains the dynamic references, that JDT
   sets for the projects on the build path), with `DEPTH_INFINITE`.
2. The second job builds the active build configurations of the projects with
   `IWorkspace.build(..., buildReferences = true, ...)`.

The build must not run in the operation of the refresh: PDE changes the class path container of a
project, whose `MANIFEST.MF` changed, only at the resource change event at the end of that
operation, often in a job of its own (`PluginModelManager$UpdateClasspathsJob`, rule of the
workspace root, no family). A build in the same operation would use the old class path, and nothing
would build the project again. The build job, scheduled after the end of the refresh, runs after
that job. Afterwards the tool joins `ResourcesPlugin.FAMILY_AUTO_BUILD`, also with `build: none`,
because an automatic build, that is still running, adds markers later.

The problems are the markers of type `IMarker.PROBLEM` and its subtypes, e.g. of JDT and PDE;
`ProblemReport` filters, sorts and cuts them. With `files` the tool also reads the markers of
their projects themselves: when the build path is broken, the Java builder removes the problems of
all files and adds one to the project. The files with unsaved changes come from the file buffers
(`WorkspaceFiles`, like the check of `CleanUpTool`), so an editor, that does not use file buffers,
is not seen.

### Import of projects

`ImportProjectsTool` does what the wizard *Existing Projects into Workspace* does without copying
(`WizardProjectsImportPage` of `org.eclipse.ui.ide`), in a job without a scheduling rule: it
searches the projects first, so that RDi can save and build meanwhile, and imports them in
`IWorkspace.run()` with the rule of the workspace root.

* `ProjectDirectories` searches like `collectProjectFilesFromDirectory()` without nested projects: a
  directory with a file `.project` is a project and is not searched further, `.metadata` is
  skipped, and the canonical paths stop links, that lead back. Unlike the wizard it also skips
  `.git`, which contains no projects.
* A directory, that is already the location of a project of the workspace
  (`findContainersForLocationURI`), is reported as `existing`.
* The project gets the name, the description and the location of `loadProjectDescription()`, like
  in `createExistingProject()`: the location is the directory, unless it is the default location,
  the directory of the workspace and the name of the project. `validateProjectLocationURI` checks
  it. RDi 9.6 accepts a project in the directory of another project.
* `open()` without `BACKGROUND_REFRESH`, unlike the wizard, so that the next tool finds all files
  of the project.

`ImportReport` builds the result; an error of one project does not stop the others.

### Clean

`CleanProjectsTool` runs three jobs with the rule of the workspace root (`ProjectProblems`): the
refresh of `get_problems`, then `IProject.build(CLEAN_BUILD)` of each project like *Project >
Clean* of the selected projects (`CleanDialog`), and then the build of `get_problems` with
`INCREMENTAL_BUILD`, which builds the projects, that they reference, too; the builders of a cleaned
project build it from scratch. Unlike `IWorkspace.build(..., CLEAN_BUILD, true, ...)` the clean
leaves the referenced projects alone. The result is that of `get_problems` (`ProblemReport` with
`build: clean`), with the warnings of files with unsaved changes. `FULL_BUILD` of `get_problems`
leaves it to each builder, what it discards; for Java and plug-in projects it removes files without
a source from the output folder like the clean.

### Open and close projects

`OpenProjectsTool` opens the projects with `IProject.open()` without `BACKGROUND_REFRESH`, like
`import_projects`, in a job with the rule of the workspace root (`WorkspaceJobs`). A closed project
has no references, so with `referencedProjects` (default `true`) the tool reads
`getReferencedProjects()` after the open, with the dynamic references of JDT (build path) and PDE
(`Require-Bundle`), opens the closed ones of them and goes on with their references; referenced
projects, that were open before, are not searched. If the references of an open project cannot be
read, the job ends with that error; the projects handled before stay in the result. In RDi 9.8 and
9.9 the reference of `Require-Bundle` to a closed plug-in project is missing, also later, while the
one of the build path is there; *Project > Open Project* of RDi 9.8 does not open that project
either.

`CloseProjectsTool` lets `ProjectEditors` find the projects with unsaved changes and close the
editors of the files of the other projects in one step in the UI thread, so that nothing can be
typed between the check and the closing, before the job with the rule of the workspace root starts,
for which the UI thread may wait. Unsaved changes are the dirty file buffers (`WorkspaceFiles`,
which also sees the LPEX editor in RDi 9.6) and dirty editors; such a project stays open with its
editors. Without closing the editors first, `IProject.close()` closes them only after their files
have gone, and the task tag scanner of iSphere (`biz.isphere.lpex.tasks`) logs `Resource ... does
not exist` - *Project > Close Project* does not. The job checks the file buffers again and closes
the projects.

`ProjectStateReport` builds the result of both tools.

### Test runs

`RunTestsTool` finds the launch configuration by its name. A type of launch configuration runs
JUnit tests, if its delegate for `run` is a `JUnitLaunchConfigurationDelegate` of JDT or a subclass,
e.g. the one of a *JUnit Plug-in Test* of PDE: the IDs of the types and the attributes of JDT JUnit
(`JUnitLaunchConfigurationConstants`) are internal in RDi 9.6.

`ILaunchConfiguration.launch()` always runs the checks of the delegate, also without a build: JDT
asks in a dialog, if the project of the launch configuration or a project, that it references, has
compile errors, and RDi asks to save editors with unsaved changes. The tool checks the same before
the launch: the markers of the Java compiler (`IJavaModelMarker.JAVA_MODEL_PROBLEM_MARKER`, without
subtypes) with severity error and the file buffers with unsaved changes in these projects. PDE
checks all plug-ins of the workspace, that a *JUnit Plug-in Test* launches; the tool does not. The
attribute `automaticValidate` of PDE (*Validate Plug-ins automatically prior to launching*), whose
dialog lists what the plug-ins miss, e.g. a newer Java, is turned off in a copy of a working copy,
like in `LaunchStarter`; without the attribute PDE does not check.

`TestRun` runs in a job without a scheduling rule, which the thread of the server joins. It
registers a `TestRunListener` of `JUnitCore` and an `ILaunchesListener2` and launches without a
build. The launch gets a monitor, that passes only the cancellation of the job on; the view
*Progress* shows the running test instead of the progress of the launch, because JDT does not tell
the number of tests in advance. The timeout starts before `launch()`, which returns only, when a
dialog of RDi is answered: `LaunchStart` runs it in a system job of its own and gives it up at the
timeout (`timeout` with a warning) or when the job of the test run is cancelled. The launch is
cancelled then, and if it starts nevertheless after a late answer, it is terminated. Until it
returns, `run_tests` starts nothing; if it fails then, its job ends with the error, which RDi logs.
If the launch took a quarter of the time or more, the warning about the timeout names its duration.
A launch, that RDi did not start, e.g. because a dialog was cancelled, has no process; it ends the
test run at once (`Launch.isTerminated()` is `false` for such a launch, so the tool must not wait
for its end). It recognizes its test run by `ITestRunSession.getTestRunName()`, the name of the
launch configuration, because the API of JDT has no link from a test run to its launch. JDT calls
`sessionFinished()` only, when the test run completes or is stopped in the view *JUnit*, not when
the launch is terminated or the test VM exits (`sessionTerminated` of the internal model). So the
results are collected test by test in `testCaseFinished()`, the failures of test classes (e.g. of a
`@BeforeClass` method) in `sessionFinished()`, and the waiting ends with `sessionFinished()`, 5
seconds after the end of the launch (`aborted`), at the timeout or when the job is cancelled; in the
last two cases the tool terminates the launch. Then it waits up to 10 seconds for the end of the
launch, e.g. of the workbench of a *JUnit Plug-in Test*. `TestRunReport` counts the results, filters
and cuts the stack traces (the default filters of the view *JUnit*) and builds the JSON.

### UI tools

The UI tools of `iAgentBridge UI Plugin` come into the server by the extension point.
`AbstractUiTool.execute()` executes a tool, if the system property `iagentbridge.uiTools` is `true`
(a test instance); otherwise it forwards the call and never reads the user interface of its own RDi.

**Forwarding.** The call names the test instance with the argument `instance`, the name of its
launch configuration. `AbstractUiTool.getInputSchema()` adds it to the schema of every UI tool in
the RDi, that forwards, and `execute()` removes it, so that a test instance with an older version
works, too. It is required also with one test instance: that one may belong to another session,
after the own one ended. `TestInstanceFinder` looks for running launches of the type *Eclipse
Application* (`org.eclipse.pde.ui.RuntimeWorkbench`); a test instance has
`-Diagentbridge.uiTools=true` in its command line (`IProcess.ATTR_CMDLINE`, set by JDT, with all
variables resolved). The command line gives the port (`-Diagentbridge.port`) and, if set, the token
(`-Diagentbridge.token`); else `TokenFile` reads the token file. The names of the system properties
and the path of the token file are those of `ServerSettings` of the core plug-in, whose package is
not exported; `TestInstance` and `TokenFile` repeat them. `Forwarding` decides: no test instance, no
or an unknown `instance`, no port, another instance with the same port (the second one has no
server, so the call could reach the wrong one), no token, or the call. `ForwardingClient` sends
`tools/call` with the same name and arguments plus `forwarded: true` over `Proxy.NO_PROXY`, without
`initialize`, because the server keeps no session; 2 s to connect, 30 s for the answer (`ui_wait`
its `timeoutSeconds` plus 20 s; the RDi, that forwards, checks this argument itself). The body goes
with a fixed length (`setFixedLengthStreamingMode`): otherwise `HttpURLConnection` sends a POST
again, when the server closes the connection without an answer, and an action would run twice.
`ForwardedResult` returns texts and images of the test instance unchanged, after a line, that names
it. `ForwardingClient.send()` also returns the kind of the outcome - answered, connection refused,
connection broken after sending, no answer in time, or rejected (token, HTTP status, no JSON) -,
which `stop_launch` decides on; only unsaved changes it finds by the start of the text of `ui_close`
(`CloseResult`). `call()` returns the result only. A server without `uiTools`, that gets a call with
`forwarded`, rejects it: if a launch with the UI tools had the port of the RDi, in which the
developer works, that RDi would forward to itself, and the chain ends with the second call.

**One call at a time per test instance.** `InstanceCalls` has a lock per name of a launch
configuration. The RDi, that forwards, takes it before it looks for the instance and sends the call:
a click, that waited in the test instance behind a long `ui_replay`, would time out here after 30 s
and run there nevertheless. After 30 s without the lock the call ends with *Nothing was sent*.
`stop_launch` takes it without `force`, before it asks `Identity`: a busy instance of version 1.2.0
does not answer `workspace_info` and would be terminated. `start_launch` takes it after the start,
until the instance answered. No call holds this lock and the one of `ExclusiveCalls` at the same
time, so that there is no deadlock.

**Threads.** `UiThread.read()` passes the code to the UI thread with `asyncExec` and waits at most
10 s; code, that gets its turn later, is skipped. Code, that starts in time and ends after it, can
give its result to a consumer, e.g. `ui_screenshot` restores a title bar, that it drew active for an
image, that nobody waits for any more; a state, that changes with `compareAndSet` only, decides who
was last. `syncExec` would block the server, as long as the UI thread is busy, e.g. in a long
operation. After the end of the display, e.g. when an action closed the last dialog of a closing
workbench, the executor of `UiThread.executor()` throws a `RejectedExecutionException`; an action
then reports, that the workbench has ended.

**Snapshot.** In the UI thread `WorkbenchStateBuilder` and `WidgetModelBuilder` build a model
without SWT types; `SnapshotWriter` writes the text outside of it. Plain composites are left out,
their children appear one level up. A password field is a `Text` with `SWT.PASSWORD` or an echo
character: the sign-on dialog of RSE sets only the echo character. A virtual table shows only its
visible rows, because other rows would make its content provider load data. When RDi is not in the
foreground, `Display.getActiveShell()` is `null`; then, and when a modal dialog blocks the active
shell, `ShellPicker` takes the deepest visible shell, that no modal dialog blocks (`ShellLock`),
modal ones first. Of two application modal dialogs side by side, e.g. the license check
"Statusinformationen" and the sign-on "Kennwort eingeben", the one opened last blocks the other one;
`Control.isActive()` tells it, the order of `Display.getShells()` does not. `WidgetRefs` keeps the
references in a `WeakHashMap` and forgets disposed widgets at each snapshot. `Mnemonics` removes the
mnemonic from texts as SWT shows them: `&&` is one `&`.

**Locators and scopes.** A locator means exactly the widget, that SWTBot 3.1.0 finds with it in its
scope, so that a script of `ui_replay` and a SWTBot test use the same text.

* `ScopeScanner` collects the widgets of a scope like the finder of SWTBot (its classes
  `ControlFinder`, `Resolvable` and `DefaultChildrenResolver`): in pre-order; a control, whose
  `getVisible()` is false, is skipped with its sub tree, the root counts as visible. For each widget
  only the first resolver, that fits its class, counts: a `CTabFolder` gives its items and its top
  right control, a `TabFolder`, an `ExpandBar` and a `ToolBar` their items, an item its control,
  every composite except a `DateTime` its children.
* `LocatorBuilder` gives each widget its locator and the index among the widgets, that SWTBot finds
  with the same method and argument before it. The locator names the ID of the data
  `org.eclipse.swtbot.widget.key`, the text (CR LF read as LF like SWTBot reads it, all `&` removed,
  on the side of the widget cut at a tab; a `Link` with its `<a>`), the tooltip as it is, the
  nearest label in front of it, if only containers, empty labels and labels `*` lie between them, or
  the type. `resolve()` finds the widget of a locator again. A `Label` and a `CLabel` have
  `label("...")` and `clabel("...")` like in SWTBot, a `Group` has `group("...")` with its text,
  which SWTBot lacks: `resolve()` finds it, `SwtBotCode` writes a comment instead. A `Sash` has
  `sash()`, `sash(1)`, ... by its index alone, which SWTBot lacks, too: `SwtBotCode` finds it with
  `widget(widgetOfType(Sash.class), index)` in its helpers.
* The items of the tool bar of a view have the methods of the view in SWTBot
  (`SWTBotWorkbenchPart`): by the tooltip only, the first item with it, without index and ID
  (`buildPartToolBar`, `resolvePartToolBar`). The tool item of the view menu has `viewMenu()` like
  `SWTBotView.viewMenu()`, only in this scope; elsewhere it is a tool item like the others, as
  SWTBot counts it there.
* `WorkbenchScopeFinder` finds the scope of a widget. A shell, that is no window of the workbench,
  is `shell("...").bot()`. In a window the nearest composite (the control itself included), whose
  data `modelElement` is an `MPart`, is the root of a view or an editor: the control of `getPane()`,
  from which SWTBot searches. `getSite().getService(MPart.class)` of the views and editors of the
  pages names it: `viewById(getId()).bot()` or `editorByTitle(getPartName()).bot()`; the names come
  from the references, because the `MPart` of a view has its ID, but the one of an editor a common
  ID. The `ToolBar` of the `ToolBarManager` of a view is `viewById(getId())`, because it lies
  outside the root. So is the tool item of the view menu of the selected view of a part stack: the
  `StackRenderer` of E4 puts it into a `ToolBar` of the stack with the data `ViewMenu` and keeps the
  `MPart` under the key `thePart` (`ViewMenus`, read in RDi 9.6, 9.8 and 9.9); for the locator
  `viewMenu()` `findRoot(scope, locator)` returns that tool bar, as `WaitForViewMenu` of SWTBot
  finds it, also in the shell of a detached view, whose other widgets are `shell("").bot()`. The rest is `workbench()`.
* Of several views or editors with the same scope only the first one in the order of SWTBot gets it
  (the references of the pages, also those of parts, that are not created yet), because SWTBot takes
  the first match; the widgets of a later one are `workbench()`, the items of its tool bar have no
  scope.
* `ShellScopeFinder` takes the shell only: for texts without locators and for checks of the locators
  outside of RDi, where no workbench runs. `WidgetModelBuilder` and `ActionTarget.record()` take the
  finder as an argument.

**Native dialogs.** SWT has no API for an open native dialog. `FileDialog`, `MessageBox` and the
other native dialogs of SWT register themselves in `open()`, if they are application or system
modal; `NativeDialogs` reads them with the internal method `Display.getModalDialog()` by
reflection, so that it needs no access to internal packages at compile time and reports no
dialog, if the method is missing. A dialog with `SWT.SHEET`, which `Dialog.checkStyle()` turns
into a primary modal one, if it has a parent (in the SWT of RDi 9.6, 9.8 and 9.9), does not
register, and a `DirectoryDialog` of the SWT of RDi 9.8 and 9.9 never (javap); *Browse...* of the
import and export wizards of Eclipse opens its dialogs with `SWT.SHEET`, *Customize Perspective*
its message boxes. For them the changed `open()` of a file or directory dialog or a message box
notes the dialog in the data `DialogWeaver.OPEN_KEY` of the display, while it is open, see *Native
dialogs, that iAgentBridge answers*; `NativeDialogs.find()` takes the registered dialog first and
else the noted one. A color, font or print dialog, that does not register, is not found. Many
dialogs leave their title to Windows, e.g. the directory dialog of *Existing Projects*: then
`getText()` is empty, and the snapshot and the refusal of `ShellLock` name the dialog without a
title (`NativeDialogs.titleOf()`). A message box the object of SWT tells completely:
`NativeDialogs.describe()` names its title, icon, buttons (`MessageBoxes`) and message (up to 1000
characters) in the snapshot (`WorkbenchState.setNativeMessageBox()`), in the refusal of `ShellLock`
and in the result of an action, that opened it and has not returned: `OpenDialogs.watch()` returns
an `OpenDialogs.Check`, whose `describeNativeDialog()` the watch of the action calls in the UI
thread, when it looks for a dialog, because the objects of SWT are read there only. `Shell.isEnabled()` does not show,
that Windows disabled the owner of a native dialog. While a native dialog is open, the UI thread
still runs the code of `asyncExec`, so a snapshot answers at once.

**Native dialogs, that iAgentBridge answers.** `ui_file_dialog` prepares the answer for the next
`FileDialog` or `DirectoryDialog`, `ui_message_box` for the next `MessageBox`, which then does not
open. In a test instance the first UI tool, that is created
(`AbstractUiTool()` with `-Diagentbridge.uiTools=true`), and in the JUnit runner of the scripts the
first `UiScriptPlayer.forThisInstance()` register `DialogWeaver`, a `WeavingHook` of OSGi, once per
lifetime of the bundle (an `AtomicBoolean`: `restartServer()` creates the tools again); the
registration ends with the bundle. The RDi, in which the developer works, never weaves.
`DialogClassRewriter` renames `open()` of the three classes with ASM to `open$native()`, unchanged,
and adds an `open()`, that first calls the `java.util.function.Function` in the data
`de.tools400.iagentbridge.dialogAnswers` of the display: it returns `null` for the real dialog, for
a file or directory dialog an `Object[]` with the result of `open()` and, for a `FileDialog`, the
file names for its field `fileNames`, for a `MessageBox`, whose `open()` returns an `int`, an
`Integer`, the button. So SWT depends on no class of iAgentBridge. Without an answer the new `open()` puts
the dialog itself into the data `de.tools400.iagentbridge.openDialog` (`DialogWeaver.OPEN_KEY`) of
the display, calls `open$native()` and in a `finally` sets the value before back, also when
`open$native()` throws: a dialog, that opens in the event loop of another one, ends before it.
With this note `NativeDialogs` finds a dialog, that SWT does not register. The Java side of the
three classes is the same in the SWT of RDi 9.6, 9.8 and 9.9 (3.105.3, 3.119.201, 3.125.2), the
native side differs; only the `MessageBox` of 3.125 has `setButtonLabels()`, whose labels are not
read. The `ClassWriter` does not compute the frames; the frames at the targets of the jumps and at
the handler of the `finally` of the new method are written explicitly, the same for both kinds of
result, because without them ASM writes the class and only the JVM rejects it, when it links it.
Only `DialogClassRewriter` has ASM types; it is loaded after `DialogWeaver` found ASM. Right after
the registration the three classes are loaded and linked, so that the JVM verifies them then.
`DialogWeaver.State` names per class, why it does not ask for an answer: the hook is not
registered, ASM is missing, the class was loaded before (the hook never sees it), or its change or
its linking failed; then `ui_file_dialog` or `ui_message_box` fails with the reason
(`AbstractUiTool.notWoven()`) and prepares nothing. A `MessageBox`, that was loaded before, does
not stop `ui_file_dialog`. An exception of the hook
would let the loading of the class fail, and Equinox would never call the hook again, so `weave()`
catches every `Throwable`. A class, whose linking failed, stays unusable until the restart:
`DialogWeaverTest` links the changed classes of the running RDi in a class loader, that defines only
them and leaves all other classes to the class loader of SWT (a class loader, that loads the signed
jars of SWT child first, fails with a `SecurityException`). In the test instances and the JUnit
runner of RDi 9.6 and 9.9 neither file dialog class was loaded at the registration (spike of
2026-12-31), and `MessageBox` was not loaded after the start of the test instances
*iAgentBridge (de)* and *iSphere (en)* of RDi 9.9 (measured with an attach probe on 2026-12-31); it
is loaded only, when a plug-in creates a box, and a plug-in, that shows one at the start of RDi,
makes `ui_message_box` fail with the state `ALREADY_LOADED`.

`DialogAnswers` (without SWT types) keeps the answers in their order; `ui_file_dialog` adds them in
the thread of the server, and `DialogAnswerFunction` takes the first one in the UI thread. It reads,
what the dialog asks, through the public getters and sets the filter path and the file name like
the real `open()`; the filter index, and in RDi 9.6 the filter path of a `DirectoryDialog`, keep
their values. An answer of the other kind, or several files for a dialog without `SWT.MULTI`,
cancels the dialog and becomes a late failure. `AbstractActionTool` takes the late failures right
after the action into its result, so it compares the number of such mismatches before and after the
action and fails an action, that opened such a dialog; one, that opens later, fails the next step.
The result of an action names the dialogs, that took an answer, and without a snapshot the answers,
that are left; the snapshot names them, too (`prepared dialog answer: ...`). `ui_close` forgets
them, `ReplayEnvironment` before every script (`beginScript()`) and after it (`endScript()`, which
`ReplayRunner` calls after every script, also a failed one); an answer, that is left after a passed
script, fails it.

`MessageBoxAnswers` (without SWT types) keeps the answers of `ui_message_box` in a queue of its own:
a message box, that comes unexpectedly, takes no answer of `ui_file_dialog`, and a file dialog none
of a box. `DialogAnswerFunction` reads title, message and style of the box; `MessageBoxes` turns the
style into the buttons and the icon like `open()` of SWT (the constructor lets only the sets OK,
OK|CANCEL, YES|NO, YES|NO|CANCEL, RETRY|CANCEL and ABORT|RETRY|IGNORE pass, any other style shows
one OK) and the name of the button into its constant. An answer fits, if the box has its button
and, with `text`, its title or message contains the text (with the case of its letters). Else the
box returns the button, that does nothing - CANCEL, else NO, else ABORT, else OK -, so that the
plug-in under test only sees values, that the box itself can return, the answer is used up, and the
mismatch becomes a late failure; `AbstractActionTool` compares the mismatches of both queues before
and after the action. The function, that both tools put into the display, is one object
(`AbstractUiTool.setAnswerFunction()`). `ui_message_box` does not answer a box, that is open
already: the developer closes it.

**Screenshots.** `ShellPainter` lets the controls draw themselves with `Control.print`, so the
image is right, also when another window covers the test instance, and the test instance never gets
the focus. `Control.print` on a shell itself returns a white image, so the image of a shell is
composed of the images of its children, from the bottom to the top (`getChildren()` returns the
topmost child first); title bar and menu bar are missing. `ShellPainter` draws the image of a
control and of a shell with `titleBar: none`; it is the fallback of `WindowPainter` and the
reference of `WindowImage.compare()`, see *Window images*. Only the `ImageData` is taken in the UI
thread; `ImageDataScaler` and `ImageLoader` scale and encode it outside. `ImageScaler` averages the
area, that each new pixel covers, because picking the nearest pixel (`ImageData.scaledTo`) drops
lines of characters and turns text unreadable.

**Window images.** `WindowPainter` draws a shell with its title bar and menu bar with the function
`PrintWindow` of Windows and the flag `PW_RENDERFULLCONTENT`, as the window manager draws it, also
when the window is covered and without activating it. It calls the functions of Windows by
reflection through the internal class `org.eclipse.swt.internal.win32.OS`, like `ForegroundGuard`:
on another platform or without a function the image of a window is not available, and
`ui_screenshot` falls back to `ShellPainter` with a hint, or fails with `file`.

* Before an image for the documentation (`file`), `drawTitleBar()` first takes the keyboard focus
  of the UI thread away (`SetFocus(NULL)`): the UI thread of the test instance has an active window
  and a focus of its own also behind the window of another program, and a dialog, that an action
  opens there, gets both, so that a field with the focus shows its selected text blue (`#0078D7`)
  with a blue focus line; once Windows took the activation away, e.g. after the test instance lost
  the foreground, it shows it without. Without the focus every image is the same, in the foreground
  and behind, and the active window and the foreground do not change. Giving the foreground away
  instead (`SetForegroundWindow` of the taskbar) would not help behind another window, and the test
  instance could not take the foreground back. The field, that loses the focus, destroys its
  blinking cursor and gets `FocusOut`: a `FilteredTree` shows its message *type filter text* gray
  instead of the selected initial text, also after the image, and a dropped down list of a combo
  closes. An image for the AI keeps the focus: the AI tests with it, and the image, which is no step
  of the journal, shall not change the state of the test, e.g. close a popup of content assist or
  end a cell editor. The focus goes first, because the exception of a listener of `FocusOut` comes
  out of `SetFocus` in the SWT of RDi 9.6 and in the one of RDi 9.8 without the handler of the
  workbench: then nothing else has changed. Then `drawTitleBar()` sends `WM_NCACTIVATE`, so that
  Windows draws the title bar active or inactive, as asked, without changing the active window,
  also when the window has the state already, and hides the keyboard cues, the underlines of the
  mnemonics and the focus rectangles (`WM_UPDATEUISTATE` with `UIS_SET`): Windows shows them, when
  the last input was a key, also in another window. For an image without title bar
  `hideKeyboardCues()` hides the cues, and for one for the documentation takes the focus away
  first. For `titleBar: active` it switches the backdrop effect of Windows 11 off for this window,
  which tints an active title bar by the wallpaper and the place of the window
  (`DwmSetWindowAttribute` with
  `DWMWA_SYSTEMBACKDROP_TYPE` = `DWMSBT_NONE`), or sets `DWMWA_CAPTION_COLOR` for
  `titleBarColor`; SWT 4630 of RDi 9.6 lacks the function. Without a color only the backdrop effect
  is off, and Windows draws the title bar untinted, white with its default settings. Without
  `titleBarColor` the color is, like the defaults of the marks, for a step of a script (`replay`)
  none, else the one, that the forwarding
  RDi passes as `titleBarColorDefault` (`UiArguments.withTitleBarColorDefault()`, `#RRGGBB` or
  empty for none, left out of the journal), else the preference of the test instance
  (`UiPreferences.getTitleBarColor()`, none by default); the journal records the color, that the
  image got. The page `UiToolsPreferencePage` disables the fields of the title bar, when
  `canFixTitleBar()` is false, e.g. in RDi 9.6, and shows the note *Not available in this RDi.*
  without a version or a reason, because the check names none. `RedrawWindow` lets the window draw
  itself again; the exception of a listener of `Paint` comes out of it like out of `SetFocus`, and
  then `prepare()` restores the title bar, the cues and the focus at once. The tool waits 300 ms
  outside of the UI thread, so that Windows can draw, takes the image in the UI thread, and
  `Activation.undo()` restores the title bar, the attribute and the cues, that were shown before
  (`WM_QUERYUISTATE`), and last gives the focus back, if no window got it since then and the active
  window of the UI thread is still the same (`givesFocusBack()`):
  otherwise `SetFocus` would activate the window of the focus again, and the SWT of RDi 9.6 to 9.9
  has no `IsWindow`. It does so once, also if it is called again after a failure. A minimized or a
  maximized shell, whose window reaches over the edges of the screen, gets no image with the title
  bar.
* `WindowImage` works on the pixels without SWT types: `cropBorders()` cuts off the invisible
  borders for resizing (`SM_CXSIZEFRAME` + `SM_CXPADDEDBORDER`), which are black below the title bar
  (the title bar goes over the whole width), and `withBorder()` draws the visible border of one
  pixel around it, which `PrintWindow` draws only at the top and black, in the gray of the screen
  (`#AAAAAA`), and makes the outside of the round corners of Windows 11 transparent. `compare()`
  checks the content against the image of `ShellPainter` in the areas of the children of the shell,
  with a tolerance of 2 per channel: the image is bad, if more than 10 % of all these pixels or
  more than half of one child differ, e.g. a white image. `Control.print` draws the border of a
  `Text` in the classic style, so some pixels always differ.
* Windows draws the texts of a `Label` (a native static control) in an active window by 1 in a color
  value of ClearType differently than in an inactive one and than `Control.print`. So that an image
  does not depend on whether the test instance is in front, `takeFromContent()` takes the pixels in
  the visible areas of the labels from the image of `ShellPainter`, where they differ by at most the
  tolerance.
* `ImagePixels` converts `ImageData` to RGB or ARGB `int[]` and back, with an alpha channel only,
  if a pixel is transparent.

**Stable image.** An image for the documentation (`file`) is taken, when the user interface has
become quiet. After the 300 ms `StableImage` (without SWT types, so that a test runs it with a clock
of its own) waits up to 1 s, until `Job.getJobManager().isIdle()`, then takes pictures, until two
pictures one after the other have the same pixels (`ImagePixels.toArgb()`), with pauses of 100 ms;
after 2 s from the start it keeps the last picture, and the result has a hint. It waits outside of
the UI thread: a `UIJob` runs in it, and a loop there would hold up the jobs. The 1 s for the jobs
leaves time for the comparison, which alone decides, if the jobs do not become idle; it compares at
least once. All pictures together wait at most `UI_TIMEOUT_SECONDS` for a busy UI thread, like the
one picture of an image without `file`, and `paint()` restores the title bar, the cues and the focus
only after the last picture. `Request.parse()` requires `width` and `height` with `file`: the size,
with which a dialog opens, can depend on an earlier dialog.

**Marks.** `MarkTarget` finds the widget of a mark and checks, that its parents show all of it:
`MarkArea.visiblePart()` cuts its bounds on the screen with the client areas of its parents up to
the shell, because a tree item, that is scrolled out of its tree, still lies within the shell, and
its frame would mark the widget at its place. The client area of a table or a tree with a visible
header contains the header; `MarkArea.belowHeader()` takes it off, so that a row under the header is
not visible. A widget, that the parents show only partly, is an error, too: the agent makes the
shell larger, `ui_screenshot` does not change the size by itself. `MarkArea` finds the area of a
mark on the pixels: for the kinds of widgets with a text the rectangle of the pixels, that differ by
more than 16 from the most frequent color of the inside of the widget, else the bounds of the
control. The inside is the client area of a `Scrollable`, the text of a combo without its button
(`ComboArea`, `GetComboBoxInfo` of Windows by reflection; the client area of a `CCombo` contains its
button, which is cut off like the one of a `Spinner`) or `getTextBounds(0)` of a tree item or a row.
`frame()` adds the free pixels (`padding`, default 3) and the line, within the part of the image
inside the border of a window (`WindowImage.getInside()`), so that a frame never covers the border;
an area outside of it has none. `MarkStyle` (without SWT types) holds the style of a frame - color,
line width, radius, padding -, reads and checks it from a mark, fills missing values with
`orElse()` and writes all values to a mark of the journal with `addTo()`. `ui_screenshot` takes a
value of the mark, else for a step of a script (`replay`) `MarkStyle.DEFAULT` (red, line 2, radius
10, padding 3), else the defaults, that the forwarding RDi passes as `markDefaults`
(`UiArguments.withMarkDefaults()`, left out of the journal), else the preferences of the test
instance (`UiPreferences.getMarkStyle()`, the color stored as `R,G,B` like the `ColorFieldEditor`).
`MarkPainter.drawFrame()` draws a frame with a `GC` (antialiasing) in its style - for an image,
whose alpha `draw()` keeps, and for the preview; `MarkStyle.arc()` limits the arc to the smaller
side of the frame less the line width less 1, because from an arc as high as the path of the line
SWT draws an ellipse, whose line leaves the frame and cuts the area.

**Preview of the marks.** The toggle button *Preview* of `UiToolsPreferencePage` in the group of
the marks is no field editor and is not stored; `setVisible(false)` switches it off. `MarkPreview`
frames the group of the dialogs as a whole and the text of its note, found like in an image
(`ShellPainter.paint()` and `MarkArea.textBounds()`), in the style of the fields
(`fromPreferences()`). The numbers have spinners (`SpinnerFieldEditor`), which keep them within
their ranges; a stored value out of the range shows the default, as `UiPreferences.getMarkStyle()`
then uses it. The text of a spinner takes any digits, while its value stays the last valid one: a
text, that is no whole number of the range (`WholeNumber.isInRange()`), makes the page invalid with
the message of the range, so that OK and *Apply* do not store the value, that the developer does not
see. A control draws only in its client area and not over its children: the frames are computed in
the coordinates of the shell, limited by its client area, and a `PaintListener` draws them on every
ancestor of the two controls up to the shell and on every control, whose bounds the rectangle of a
frame cuts (`MarkArea.visiblePart()`), also inside the frame, where the arc of a corner runs.
Listeners of `SWT.Move` and `SWT.Resize` on the ancestors and the controls compute the frames again,
when the page scrolls or changes its size - not, when the shell moves, as the frames are in its
coordinates; a control, that the client areas of its ancestors show only partly, gets no frame. The
page redraws the preview after every `propertyChange` - a color comes as `colorValue`, a number as
`VALUE` at every `Modify` and `Selection` of its spinner - and after `performDefaults()`.

**Language and rendering of images.** `ImageLanguage` takes the language from the folder after the
last segment `nl` of the path of an image, if it has the form of a language - two letters, maybe
with a country (`nl/de/`, `nl/de_DE/`, `nl/es_419/`, not `nl/images/` or `nl/img/`) -, and compares
it with `Platform.getNL()` before anything changes. `RenderingReader` reads in the UI thread what
the look of an image depends on: `SWT.getVersion()`, `os.name` and `os.version`, the DPI of the
display, the property `swt.autoScale`, the theme of the preference
`org.eclipse.e4.ui.css.swt.theme/themeid` and the font of dialogs. `Rendering` writes and compares
these values without SWT types; `ui_journal` puts them into a script with images, `ReplayRunner`
checks them and the language before the first step of such a script, if it writes images.
`UiScript.hasImages()` is the one definition of a script with images (a step of `ui_screenshot` with
`file`): `ui_journal` reads the rendering in the UI thread only for such a script. The result of an
image with `file` names the rendering, too.

**Actions.** `AbstractActionTool` checks the arguments outside of the UI thread, then
`UiThread.act()` passes one runnable to the UI thread: it checks the target, records the action in
the journal and sends the events. An action may open a modal dialog, whose event loop runs, until
the dialog is closed, so the server thread waits 1 s and then passes a probe: if the probe runs
while the action has not returned, an event loop runs within the action. As a rule it is that of a
dialog, and the tool returns the snapshot of it. `OpenDialogs.watch()` notes the shells before the
action and tells, whether it opened one; if not, `ActionWatch` puts the stack of the UI thread into
the result, down to `UiThread.act()` - read in the JVM itself, because `jstack` needs a JDK of the
same JVM as the test instance (HotSpot or OpenJ9). A state, that changes with
`compareAndSet` only (waiting, started, finished, expired, abandoned), decides between the start of the action and the end of the deadline: an action, that has not
started, when the deadline ends, never runs, so that a repeated call does not click twice. An
action, that ends after its tool returned, sets its entry in the journal and reports a failure
through `PendingFailures` to the next UI tool. All work of a call in the UI thread shares one
`Deadline` of 20 s, below the 30 s of the forwarding. The snapshot after an action runs after all
code, that the action passed with `asyncExec`. A path in a tree (`ui_select`) is a prelude of steps,
one runnable for each level, because a viewer like the one of *Remote Systems* creates the children
only, when the UI thread is free; between the steps the server thread waits for the next item.

**Journal and scripts.** `Journal` keeps the last 1000 entries - actions, waits (`ui_wait` records
its condition before it waits), checks (`ui_expect`) and images (`ui_screenshot` with `file`) - with
the scope and the locator of the widget, for a tree item or a row the locator of its control and the
texts of its path; the first line of the result of a recorded call names its number. A call with the
argument `replay: true`, with which `ui_replay` calls the tools, is not recorded. `JournalExport`
turns entries into a script (`UiScript`, JSON with one step per line, written and read with Gson) or
into text: a step has the arguments of its tool with `scope` and `locator` instead of `ref`, and
`item` or `row` for a tree item or a row - not `path`, which is an argument of `ui_menu`. Only
entries with the result `ok` and pending ones become steps, but not an action on a widget without a
locator, not an image with a mark of such a widget, not a drop of `ui_drop` on such a target and not
`gone` with a reference
(`ReplayStep.isReference()`, also with blanks around it), which `ReplayStep` rejects. With `file`
the path of an image is written relative to the folder of the script, if both lie on the same
drive, and so are `path` and `paths` of `ui_file_dialog`; `ReplayStep.resolveFile()` resolves them
against the folder of the script. The target of `ui_drop` and a mark of `ui_screenshot` are objects
with the same fields (`ActionTarget.locationOf()`; without a locator `ref` and `target`, so that
`JournalExport` leaves the step out); `ReplayStep.Location` reads them, `ReplayEnvironment` finds a
target of a drop like the target of the step, acting, and passes its reference as `target`. `Expectation` compares the node, that `WidgetModelBuilder.describeTarget()` builds for a
widget or an item, with the expected text, value, state words and weights.

**SWTBot code.** `SwtBotCode` turns the same steps as a script (`JournalExport.steps()`, each step
with its entry) into code of SWTBot 3.1.0, as text without SWT types: per step a comment with its
number and tool, then `bot.`, the scope, the locator and the call of SWTBot for the tool. The scope
`workbench()` is a helper method; `withId("...")` becomes the method of the type of the entry, e.g.
`textWithId("...")` - a tab or a tool item, whose type does not tell the method, becomes a comment.
`ui_resize` and `ui_expect` with `weights` on a sash become the helpers `setWeights()` and
`weights()`, which find the sash by the scope and the index of `sash()`. `viewMenu()` of SWTBot is
the menu, not the tool item: `ui_menu` becomes `viewMenu().menu(...).click()`, any other step on the
tool item a comment. `ui_drop` becomes a comment: `dragAndDrop()` of SWTBot drops only on a widget
with its own `DropTarget` - on a label of a composite, that takes drops, it would do nothing -, sends
fixed operations and goes on after a refusal in `dragOver`.
The helper methods (`Helper`) carry their imports; the code has only the helpers, that it calls,
and the imports, that they and the body need. It never writes keys, `typeText()` or `activate()`;
what SWTBot cannot do becomes a comment with the step. The calls and their signatures are read in
the sources of SWTBot 3.1.0 (the `*.source` bundles of its update site). Whoever changes an action,
its arguments or what the journal records, checks the replay (`ReplayStep`, `ReplayEnvironment`)
and the SWTBot code (`SwtBotCode`) in the same commit. Every tool of the UI plug-in takes its name
from `UiToolNames`, and so do these classes, so that the compiler checks every name; a tool, that a
script may have, belongs to `ReplayStep.getTools()` and to the tools of `ReplayEnvironment`, which
`UiReplayToolTest` compares. Whoever changes `SwtBotCode`, compiles the
code of every row of the table in [SWTBot Code of
`ui_journal`](https://tools-400.github.io/iagentbridge/help/html/reference/ui_journal.html#swtbot)
outside of RDi against SWTBot 3.1.0 and the bundles of RDi 9.6, and in RDi with the `MANIFEST.MF`,
that [the help](https://tools-400.github.io/iagentbridge/help/html/tutorials/swtbot_test.html)
names.

**Replay.** `ReplayRunner` plays scripts without SWT types; the test instance is behind its
interface `Environment`, so that a test runs it with a clock of its own.

* It reads each script and all its steps (`ReplayStep`, locators included) before it runs one, skips
  a script of another language, runs the steps until the first failure, takes then the snapshot and
  the new errors of the error log and closes the dialogs of the script. An interrupt of the thread
  ends the run.
* It keeps the time of `timeoutSeconds` for all scripts. A step of `ui_wait` gets at most the time,
  that is left. A step, whose cut wait ended without its target (`Environment.isWaitFailure()`), is
  *stopped* with the new errors of the error log; a failure of its action after the target was found
  stays *failed*. The snapshot and the closing after a failure get together 5 s or the rest of the
  time, the closing at least 2 s. The reserve of the forwarding in `UiReplayTool` is the sum of
  these bounds and of an action.
* A late failure of an action fails the next step of its script. One, that ends after the last step,
  e.g. because the closing of the dialogs lets the action go on, is taken before the next script and
  after the last one and named under the script, that played last; those before `ui_replay` come
  first in the result.
* `play()` returns the result per script (`Report` with a `ScriptResult` per script: name, kind and
  text with the late failures); `run()` writes it as the text of `ui_replay`.
  `ReplayRunner.forTestRunner()` also skips the scripts with `requires`.
* `ReplayRunner.Images` says what the steps of `ui_screenshot` do: `SKIP`, `WRITE`
  (`screenshots: true`) or `CHECK` (`screenshots: "check"`). For `CHECK`
  `ReplayStep.checkingImage()` adds the internal argument `checkImage`; `ui_screenshot` then takes
  the image as for writing, but compares it outside of the UI thread with its file
  (`ImageLoader`, `ImagePixels.toArgb()`) instead of writing it, and saves it in full size in the
  folder of the screenshots. `ImageComparison` (without SWT types) compares the pixels - two
  transparent pixels are the same - and attributes each pixel, that differs, to the last area of
  `ImageWidgets`, that contains it: the frame of a shell (title bar, menu bar and border, outside of
  its client area), the visible controls, rows of trees and tables and tabs, cut by the client
  areas of their parents like the marks, a parent before its children, the child in
  front last. The result names the number, the rectangle and at most five widgets, those with the
  most pixels first. `Environment.takeImageCheck()` passes it to the runner, which writes a line
  per image under a passed script and counts `same` and `differs` in the line `Images`.
* `ReplayRunner.Isolation` (`on()` with the way out of the caller, or `off()`): with it, before each
  script `Environment.resetRememberedState()` resets what outlives a script, and `listObjects()`
  returns the projects, launch configurations and connections before and after it
  (`WorkspaceObjects`). The result of the script names a reset with the script, that played before
  (`Environment.getLastScript()`, else `an earlier call`), and the new and the missing objects
  (`left behind: ...`). A reset, that fails, fails the script before its first step and names the
  way out. Objects, that cannot be read before or after the script, do not stop it: the result
  says so instead of naming those, that it left behind (`ScriptResult.getUnreadObjects()`).
  `ui_replay` switches it on with `screenshots` (`UiReplayTool.Request.isIsolation()`),
  the JUnit runner with `-Diagentbridge.uiScripts.screenshots=true`
  (`UiScriptPlayer.isIsolation()`); `"isolation": false` and
  `-Diagentbridge.uiScripts.isolation=false` switch it off. `RememberedDialogState` sets the private
  static fields `PreferenceDialog.lastPreferenceId` and `PropertyDialog.lastPropertyId` (internal)
  to `null` by reflection; both exist in RDi 9.6, 9.8 and 9.9. `RseConnections` reads the
  connections through `RSECorePlugin`, an optional dependency of the plug-in: without RSE or before
  its registry is active, the connections are not compared. The isolation deletes nothing, and it
  does not reset dialog settings, until the check of the images shows a case.

`ReplayEnvironment` is the test instance:

* A step waits in looks of the UI thread with pauses of 200 ms outside of it, until
  `WorkbenchScopeFinder.findRoot()` finds the root of its scope and `ScopeScanner.find()` the
  widget, visible and, for an action, enabled, and calls the tool with the reference of the widget.
* `OpenDialogs.closeOpenedSince()` closes the modal shells, that were not there before the script,
  like *Cancel*, and names those, that stay open (`ClosedDialogs`). A question, that a dialog asks
  in an event loop of its own, while it closes, e.g. in `performCancel()` of a wizard, is closed
  like ESC by a timer, that runs only in that event loop, else the closing would wait for the user.
* A dialog, whose closing throws an exception, also a `LinkageError`, e.g. in a listener of the
  plug-in under test, counts as still open and is named with the exception; the closing goes on with
  the other dialogs. If the closing or the snapshot fails as a whole, also with a `LinkageError`,
  the runner names the reason instead.
* An unexpected exception of a step and the exception of a dialog, whose closing failed, go with
  their stack trace to the error log (`AbstractUiTool.logError`).

**JUnit runner.** `UiScriptRunner` stays thin; the rules and the texts lie in the UI plug-in:

* `UiScriptPlayer.findFolder()` finds the folder of `@UiScriptFolder` in the bundle of the test
  class (`FileLocator.toFileURL()`, so the images of a project of the workspace are written into the
  project), `list()` its scripts in the order of `ui_replay`. A missing annotation, folder or script
  is an `InitializationError` of the class.
* Each script is a test and plays with a run of `ReplayRunner.forTestRunner()` of its own: 600 s
  for the script, 10 s for a target, the `ReplayEnvironment` of the RDi of the test. A run of its
  own gives JUnit the result of the script, when it ends. Late failures, that come before a script,
  belong to the script, that played last (`ScriptResult.isPlayed()`), whose test has ended:
  `UiScriptPlayer` collects them with its name, also those, that `ReplayRunner` took at the end of
  a passed script (`ScriptResult.getLateFailures()`; a failed script has them in its message),
  `takeFailuresAfterTheScripts()` adds those after the last script, the objects, that scripts
  left behind, and the scripts, before or after which the objects could not be read (isolation),
  and `UiScriptRunner.classBlock()` throws them after the children as one failure of the test
  class, the way of `@AfterClass`. The resets of the isolation are expected and not reported.
* `UiScriptPlayer.Result` turns *passed* into a passed test, *skipped* into an assumption, that
  failed (`AssumptionViolatedException`; JDT shows it as ignored and keeps the reason as its trace,
  which `run_tests` returns under `ignored`), and *failed*, *stopped* and *not run* into an
  `AssertionError`. Both have no stack trace: the message names the step.
* `UiScriptPlayer.forThisInstance()` fails without a workbench and in the UI thread, where the
  steps would wait for themselves: the launch configuration must clear *Run in UI thread*.

**Events.** `WidgetEvents` sends the events of a user with `notifyListeners`, in the order of SWTBot
3.1.0 (its sources are in the jar `org.eclipse.swtbot.swt.finder`), but all events of an action in
one runnable, and never `Display.post`, `setFocus()` or `forceActive()` - SWTBot's `setFocus()`
calls `forceActive()`, which brings the test instance to the front. An event to a widget, that is
disposed meanwhile, e.g. a button, whose click closed its dialog, is skipped. ENTER clicks the
default button with these events, not with `Shell.traverse(SWT.TRAVERSE_RETURN)`, which sends
`BM_CLICK` to Windows; ESC is `Shell.traverse(SWT.TRAVERSE_ESCAPE)`, which closes the shell without
input of the operating system. `MenuWalker` lets a menu fill itself with `Show` before it reads the
items; it selects an item like `SWTBotMenu.click()`: `Hide` to the menus above it, then `Selection`.
`ViewMenus.show()` renders the view menu of a view with the presentation engine like
`StackRenderer.showMenu()`, but never shows it: shown, it is a native popup menu with an event
loop of its own, which the events of the UI tools do not reach. So `ui_click` refuses its tool item
and `ui_command` the command `org.eclipse.ui.window.showViewMenu`, and `ui_menu` selects the item in
the menu, that is not shown, and then disposes it like the `StackRenderer`, unless a `MenuManager`
keeps it; this step also becomes SWTBot code.
Other actions can open a native popup menu, e.g. `ui_command` with
`org.eclipse.ui.window.showSystemMenu` or `org.eclipse.ui.window.showContextMenu`, `ui_key` with
`Ctrl+F10` or `Alt+-`. `NativeMenus` finds it: SWT has no API, that lists the open menus, so a
filter of the display on `Show`, added at the first query, keeps the popup menus, that were shown,
and `isVisible()` tells the one, that is open on the screen - a menu, that `MenuWalker` only fills,
is not visible. `AbstractActionTool.execute()` gets this query like the guard for the foreground;
while a menu is open, the runnables of an action and of a step refuse everything but `ui_menu` and
`ui_key` with `nativeMenu` (`Action.isForNativeMenu()`), and the read after the action, the one of
the snapshot, names an open menu in the result and marks the entry of the action
(`JournalEntry.markOpenedNativeMenu()`, not part of a script). `ui_menu` with `nativeMenu` selects
with `MenuWalker.select(item, menu)`, which sends no `Hide` to the open menu: `setVisible(false)`
closes it, and Windows sends `Hide` itself, before the `Selection`. `ui_key` `ESC` with
`nativeMenu` closes it with `setVisible(false)`. Both record the target `nativeMenu` without a
locator on the shell of the menu; `SwtBotCode` writes a comment for them and for the marked action,
and `ui_replay` closes an open native menu before the dialogs of a failed script.
A radio item of a menu or a tool bar is selected like SWTBot does it: the radio item of its group,
that was selected before, gets `Deactivate`, is deselected and gets `Selection`; a menu with
`SWT.NO_RADIO_GROUP` has no group. A context menu starts with `MenuDetect`. `KeyEvents` sends
KeyDown and KeyUp; an `LpexWindow` has no key listener of its own, so its keys go to `textWindow()`.
These events can trigger shortcuts of the workbench, e.g. `Ctrl+F10` opens the view menu, but
DELETE is no key of LPEX in RDi; a command of the workbench goes with `ui_command`, independently of
the key binding. `LpexEdits` inserts the text of `ui_lpex` with `insertText` and closes it
with `undo check`, like the change of a key, so that LPEX counts it and an undo takes it back on its
own, and then with `parse`, so that the RPG parser of RDi colors it at once; a read-only document is
rejected. After `setText` a field gets KeyUp and FocusOut: JFace field editors check their value on
KeyUp (`VALIDATE_ON_KEY_STROKE`) or on FocusOut (`VALIDATE_ON_FOCUS_LOST`), not on Modify.

**Sashes.** Under Windows a `Sash` moves only in its native code (`WM_LBUTTONDOWN`, `WM_MOUSEMOVE`,
`WM_KEYDOWN`), which events of `notifyListeners` do not reach. `ui_resize` sets the weights of its
`SashForm` with `setWeights()` instead (`SashMover`), without events: one weight for each area, also
for a hidden one, as SWT wants it. A position or a movement in pixels becomes weights at the current
size: the two areas next to the sash share their weights in the ratio of their new sizes and keep 20
px each, like `SashForm.onDragSash()` at the end of a drag (`SashWeights`). The journal records the
weights, that were set, in place of pixels (`ActionContext.record(ActionTarget, String)`), because
`SashFormLayout` divides by the weights at every size: `ui_screenshot` with `width` and `height`
after the step then gives the same pixels at every size of the window before it. A sash outside of a
`SashForm` and a `SashForm` with a maximized area are rejected. The snapshot shows a sash with its
orientation and the weights of its `SashForm` (`getWeights()`, per mille of their sum), which
`ui_expect` with `weights` compares as they are. *Run Configurations* stores its weights, when it
closes (`persistSashWeights()`): a script, that moves its sash, sets it back at its end.

**Drag and drop.** `ui_drop` drops in process: `DragAndDrop` sends the events of a drag and drop with
`notifyListeners` to the `DragSource` (`control.getData(DND.DRAG_SOURCE_KEY)`) and to the
`DropTarget` (`DND.DROP_TARGET_KEY`), all in the one runnable of the action, as Windows sends them in
the loop of `DoDragDrop`. The rules are those of `DropTarget.DragEnter`, `DragOver`, `Drop` and
`setEventData` and of `DragSource.drag` and `GetData` of SWT win32, the same in 3.105.3, 3.119.201
and 3.125.2 (javap, S0 of the plan of 2027-01-01); `DropOperations` holds those of the operations
without SWT types.

* Never `SWT.DragDetect`: the `DragSource` would start `COM.DoDragDrop`, the modal loop of Windows,
  which drops, where the real mouse is. SWTBot sends it, after it removed the listener of the
  `DragSource` by its class name. For the same reason a control source gets no event before
  `DragStart`: `StyledText.handleMouseDown` calls `forceFocus()` and, on a point in the selection,
  the native drag detection (all three SWT). A tree item or a row is pressed like
  `SWTBotTreeItem.dragStart()` without `setFocus()` and without `MouseUp`
  (`WidgetEvents.pressForDrag()`): one, that is not selected, is selected, a selected one keeps the
  selection, so that several items are dragged.
* The flow: `DragStart` (`doit` false: the end without `DragEnd`, like SWT); the operations, that
  source and target allow, the operation of the keys (`operation` of the tool) with the rule of
  `DROP_DEFAULT`, and the data types of the source, that a transfer of the target supports - none:
  no event of the target; `DragEnter` and always `DragOver` at the same point (never
  `DragOperationChanged`), with the selection of the type (`TransferData.sameType`) and of the
  operation after each, one operation of the detail after `DragEnter`, all after the others;
  refused in `dragOver`: `DragLeave` instead of `Drop`, like OLE; else `DragLeave` with the item,
  `DropAccept`, refused: no `Drop`; the data (see below), without data `Drop`
  with `DROP_NONE`; `Drop` with the same event as
  `DropAccept`, like SWT; then exactly one `DragEnd` with the operation at the end and `doit`, if it
  is not `DROP_NONE` (SWTBot sets it the same way; Wine's OLE would say `true`). The item of the
  events is `getDropTargetEffect().getItem(x, y)` at the point in points of the display.
* The control under the point, like `WindowFromPoint`: from the control of the target downwards the
  topmost child (`getChildren()` starts with it), that is visible (the test of `ActionTarget`) and
  enabled and contains the point; then upwards the first control with a `DropTarget` up to the shell.
  The drops of the developer on a label of the iSphere designer reached its composite, so Windows
  passes the drop on (finding F1 of the iSphere tests: the hint label lies in a composite, whose
  `DropTarget` vetoes without a transfer). Without a `DropTarget` up to the shell the action is
  refused with the drop targets of the shell.
* `DndEvents` creates `DNDEvent` and sets `dataType`, `dataTypes`, `operations` and `feedback` by
  reflection and calls `TransferData.sameType()`: the listeners cast to `DNDEvent`, whose class is
  package private, like SWTBot does it. It checks the reflection once; if a later SWT changes it,
  `ui_drop` is refused with the reason before it does anything.
* The data (decision E5 of the plan, version 3.2): like `DropTarget.Drop` the transfer of the target
  reads them with `nativeToJava` through the `IDataObject` of the source (`TransferData.pIDataObject`),
  whose `GetData` sends `DragSetData` - up to 12 times with pauses, when it fails, like in RDi - and
  converts the data with `javaToNative`: the target gets a copy and the failures of the conversion like
  from SWT, for every transfer. An exception of the conversion - in the SWT of RDi 9.6 also of a
  listener of `DragSetData` - ends the drop without `Drop` and with a result, that names it, then one
  `DragEnd` with `DROP_NONE`; whether SWT sends it after a real `DoDragDrop`, is not measured. From
  `DragEnter` to `Drop` the common data types carry the `IDataObject`, like `setEventData` sets it, so
  that a listener, that calls `nativeToJava` itself, gets the data, and the drop holds a reference of
  its own to it (`AddRef` and `Release` of the internal wrapper `IDataObject`), like the `DropTarget`,
  so that it lives on, when a listener disposes the source; the target gets `Drop` with `DROP_NONE`
  then. After such a dispose in `dragEnter` or `dragOver` the `DropTarget` of RDi 9.6 fails instead with
  a `NullPointerException` in `DragSource.EnumFormatEtc` at its next `DragOver` or `Drop`; `ui_drop`
  does not copy that. `DndData` reaches `DragSource.iDataObject`, `createCOMInterfaces` and
  `releaseCOMInterfaces`, the address of the COM object, `TransferData.pIDataObject` (Windows only),
  `Transfer.nativeToJava` and the wrapper by reflection and checks them before the drop. RDi 9.6
  creates the COM objects of a `DragSource` in its constructor, RDi 9.8 and 9.9 only in `drag()`: if
  the source has none, the drop creates them and frees them afterwards. Measured against the real
  `DropTarget` with its COM callbacks and the real `IDataObject` (`DragAndDropLikeSwtTest`,
  `DragAndDropDisposedSourceTest`).
* An exception of a listener leaves `notifyListeners()` in the SWT of RDi 9.6: after `dragStart`
  nothing follows, like in `DragSource.drag()`, whose `DragStart` lies outside of its `try`; after a
  later listener the target gets `DragLeave`, if it was entered and not left, and the source
  `DragEnd`, their own failures dropped, and the exception ends the action like every action in 9.6.
  Since RDi 9.8 `ListenerFailures` holds it, `notifyListeners()` returns, the `DNDListener` skips
  `updateEvent`, so the fields stay as before the listener, and the drop goes on like in RDi.
  `UiDropTool` runs the drop in a `ListenerFailures.run()` of its own, so that a listener, that
  failed, comes before a refusal in the result.
* In RDi 9.6 the effects of a `DragSource` run before `dragStart` of the listener (3.105
  `DNDListener`): after a refusal or an exception in `dragStart` the `TreeDragSourceEffect` of a tree
  with `SWT.MULTI` and the `TableDragSourceEffect` keep their drag image until the next `DragEnd`,
  like in the real RDi 9.6. Since 3.119 the effect runs after the listener, only with `doit`.
* A refused drop - not dragged, no common operation or type, refused in a listener, no data, a failed
  conversion - throws
  an `ActionRejectedException` after the journal, like `ui_menu` with a disabled command, so that the
  step fails in `ui_replay` and in the JUnit runner.

**Checks.** `ActionTarget` checks, that the control of the widget is visible and enabled. Before the
events it activates the view or the editor of the widget like a click into the part, because the
events alone do not activate it, and the items of a context menu would use the selection of another
part: the `CTabFolder` of its part stack gets `Selection` with the tab of the part - the tab, that
E4 marks with the data `modelElement`, not the tab of a page of an editor with pages like the Screen
Designer. For an item of the tool bar of a view, which lies in the top right of the folder, it is
the tab, that the folder shows. A viewer reuses its tree items and table rows, when it is refreshed,
so a snapshot remembers the text of each item, that it shows: `WidgetModelBuilder` puts the text
into the node, `SnapshotWriter` collects the nodes, that it writes - not those after the cut -, and
`WidgetRefs.remember()` keeps them. An action on an item with another text is rejected. After an
action, that closed its dialog or dropped its item, `ActionTarget.describe()` returns the
description from before. `ShellLock` decides, whether a dialog blocks the shell: first
`NativeDialogs`, because the internal method `Control.isActive()` of SWT does not see, that a native
dialog blocks its parent; a native dialog blocks all shells, also one, that SWT does not register
and the changed `open()` noted, because it is not tested, whether Windows disables only its
parent; then `Control.isActive()` by reflection, which covers the modal styles of
SWT; `Shell.isEnabled()` does not show the block. If the method is missing, the deepest visible
application or system modal shell and its descendants are free; of two equally deep ones the first
of `Display.getShells()`. The message names the deepest visible modal shell, that is free itself:
the dialog, that a user could operate - first one, that hangs on the blocked shell by a chain of
modal shells, because a primary modal dialog blocks only its parent; if none is free, e.g. because
the last one is disabled, the deepest other visible modal shell, that hangs on the blocked shell or
is application or system modal.

**Foreground.** A dialog, that an action opens, may lie on top of the other windows, although the
test instance does not get the foreground: the keyboard stays with the window of the developer. It
does so, when the test instance runs in the debugger; when it runs without, Windows puts the dialog
behind the window in the foreground. `ForegroundGuard` remembers at the start of an action, whether
a window of another process is in the foreground; if so, it puts the active shell of the test
instance behind all windows (`SetWindowPos` with `HWND_BOTTOM` and `SWP_NOACTIVATE`) after each
activation of a shell during the action and at its end, with `asyncExec`, after `Shell.open()`. It
calls the internal class `org.eclipse.swt.internal.win32.OS` by reflection. The preference *Dialogs,
that an action opens in the test instance* (`UiPreferences`, page `UiToolsPreferencePage`) turns the
guard off. The RDi, that forwards a call, adds its preference as the argument `keepDialogsBehind`,
which no schema names; the test instance uses its own preference only, when the argument is missing.

**Failures of listeners.** Since the SWT of RDi 9.8, `notifyListeners` passes an exception of a
listener to the runtime exception handler of the display, an error to its error handler, and the
workbench sets handlers, that do not throw them again. `ListenerFailures` puts handlers in front for
the time of an action; they pass every failure on and hold those of the own calls of the action. A
failure, above whose frame of the action a frame of `Display.readAndDispatch`,
`Synchronizer.runAsyncMessages` or `Display.runTimer` lies, comes from a nested event loop, also the
one of a native dialog, and is not held. While a native dialog is open, nothing is held: the loop of
the dialog also runs listeners without such a frame, e.g. the `Settings` listeners, when Windows
reports a changed setting. The frame of the action is found by the depth of the stack at its start,
not by the name of a method, because all actions run the same code. The SWT of RDi 9.6 has no such
handlers: there the exception reaches the action.

A listener may also catch the exception of a command and only log it: `CommandAction` and
`CommandContributionItem` of the workbench do so, e.g. when *File > Export...* is enabled, but its
command not, because the view *Object Table* is the active part (RDi 9.9), and the action would
report success. The log does not show it reliably: the workbench of RDi 9.6 logs the cause of an
`ExecutionException` instead of the exception, and `CommandContributionItem` goes through the
`StatusManager`. So for the time of an action `ListenerFailures` adds an
`IExecutionListenerWithChecks` to the command service of the workbench
(`ICommandService.addExecutionListener`): `Command.executeWithChecks` reports to it a command, that
is not defined, not enabled or not handled, and the `ExecutionException` of a handler, in the
thread, that executes the command, before it throws the exception (run against
`org.eclipse.core.commands` of RDi 9.6 and 9.9). In RDi 9.6 the `ExecutionException` of a handler
does not reach it: the dependency injection of E4 wraps it in an `InjectionException`, which
`HandlerServiceHandler` of `org.eclipse.e4.core.commands` 0.11 does not unwrap, so
`executeWithChecks` reports nothing after `preExecute`; there an action, whose handler failed,
reports success, and only the error log shows the failure (run with the classes of RDi 9.6). It
holds those, that the UI thread executes in the own calls of the action, by the same rules as
above, also when the caller handles the exception itself; the exception of the action comes first,
e.g. the one, with which `ui_command` reports a command, that is not enabled.
`ListenerFailedException.ofCommand()` words them: `NotEnabledException` and `NotHandledException`
as a command, that did not run, with the hint `Hints.SELECT_OR_ACTIVATE`, which a disabled menu
item has, too, the others as a command, that failed. A test gives a `CommandManager` of its own
(`ListenerFailures.CommandListeners`).

**Commands.** `ui_command` executes a command with the handler service of the workbench window.
Handlers, that depend on the active part, e.g. *Save*, may be disabled, while the test instance is
in the background.

**Error texts.** Every error text of the UI tools and the launch tools, that reports a state, tells
the agent, what to do next: repeat, take a snapshot, operate a dialog, restart the test instance or
ask the developer. Hints, that several texts share, are constants of `Hints`; `Hints.after()`
appends one to a text, whose end comes from outside, e.g. an answer of the test instance, as a
sentence of its own, and `Hints.askDeveloper()` names, what the developer shall do in the RDi, that
the UI tools cannot reach. A launch, that the agent did not start, belongs to the developer: the
hints never tell the agent to stop it. A text, that is built in code with widgets, a display or
launches, lies in a package visible static method next to it, so that a test checks it without them.

**Instructions and guide.** Every session of a client loads the instructions of the server, once per
connected RDi. So `instructions/ui-tools.txt` of the UI plug-in, contributed with the element
`instructions` of the extension, see [Tools](#tools), only has the purpose of the UI tools, the
rules, that always hold, and the pointer to `ui_guide`. The workflow for the agent is in the topics
of that tool, the files `instructions/guide/<topic>.txt`: `test` (the questions to the developer and
the steps from `get_problems` to `stop_launch`), `scripts`, `images` and `lpex`. New findings go
there. The texts name no plug-in and no port, because they serve the development of any plug-in, and
they say nothing, that the descriptions of the tools or the hints of the error texts say already.
Some clients hide or cut the instructions, so the descriptions of `start_launch`, `ui_journal`,
`ui_replay`, `ui_screenshot` and `ui_lpex` point to `ui_guide`, too. Whoever changes a UI tool or a
launch tool checks the instructions and the guide in the same commit; whoever changes the
instructions or a description checks with new sessions of `claude -p`, that they still read the
guide, see [Tests](#tests).

`UiGuideTool` implements `IMcpTool` directly: it needs no test instance and has no argument
`instance`. It reads the files through its bundle, so outside of OSGi only the choice of the topic
can be tested; `UiGuideTest` reads the files.

**Error log.** `UiErrorLogTool` reads `Platform.getLogFileLocation()` in the server thread, so it
answers also, while the UI thread is busy. The `.log` of Equinox is UTF-8: `!SESSION` before the
first entry of a start and at the start of every file after a rotation, followed by a header up to
the first `!ENTRY`; `!ENTRY <plug-in> <severity> <code> <date>`, `!MESSAGE` with continuation lines,
`!STACK <code>`, `!SUBENTRY <depth> ...` for child entries and an empty line after each entry;
severities 0, 1, 2, 4 and 8. Messages and stack traces may contain empty lines too, so only
`!ENTRY`, `!SUBENTRY` and `!SESSION` end an entry, and `ErrorLogEntry` drops the empty lines at its
end; it collects the lines in a `StringBuilder`, because a stack trace may have thousands of lines.
A start without an entry writes no `!SESSION`, so `since: session` takes the start time of the
system property `eclipse.startTime` (else `RuntimeMXBean.getStartTime()`); a time must be the whole
argument, so that a zone like `Z` is rejected and not ignored. The numbers of the backups
`.bak_<n>.log` run in a circle, so the tool reads the current file only; if a backup contains a
`!SESSION` with this start time, the first line says, that earlier entries of the session are in
the backups. `ErrorLogReport` shows at most 20 child entries of an entry and their number.
`Files.readAllLines` reads the log, so that Equinox can still rename it at a rotation; an open
`FileInputStream` lets `File.renameTo()` fail.

**Working on the UI plug-in.** The RDi, in which you work, offers the tools and the instructions of
its installed UI plug-in. New tools or arguments of the workspace reach an agent only directly on
the port of the test instance, e.g. with `claude -p --mcp-config`, until they are installed in that
RDi and a new session of Claude Code starts; a changed text of the instructions reaches an agent
only in a new session, too.

### Launch tools

`start_launch`, `stop_launch`, `list_launches` and `check_launch` implement `IMcpTool` directly,
not `AbstractUiTool`: they run in the RDi, in which the developer works, and reject in a test
instance.

**Checks of launch configurations.** AI sessions wrote launch configurations by hand and missed
required plug-ins, the lists of RDi 9.6, ports and the Java of the JRE; `start_launch` starts
without the validation of PDE (see below), so the test instance silently lacked plug-ins.
`check_launch` checks the configurations of the types *Eclipse Application*, *JUnit Plug-in Test*
and *JUnit* before the start with the rules L1 to L10 of `LaunchConfigurationRules`, which hold for
every user of iAgentBridge; conventions of a project, e.g. its ports, are not checked. The rules
read `CheckedLaunch` and `BundleCatalog` and need no Eclipse types. `LaunchFacts` reads the
attributes with `getAttributes()`, because RDi 9.6 saves `selected_*_plugins` as a text with commas
and newer versions `selected_*_bundles` as a set. Like PDE at the start it gives a missing attribute
the default of PDE - a configuration, that an agent wrote as a file, may lack `default` or
`automaticAdd`, which PDE reads as `true` -, reads `default` before `useCustomFeatures` and does not
count `usefeatures`, which only the dialog reads (executed in the review with `BundleLauncherHelper`
of RDi 9.6, 9.8 and 9.9). PDE of RDi 9.6 knows only `selected_*_plugins`, and PDE of 9.8 and 9.9
copies them into `selected_*_bundles` at the start (tested during the review of the plan with
`BundleLauncherHelper.migrateLaunchConfiguration`), so L7 reports lists, that differ. L2 asks the
server at the port of a configuration with `Identity`, whether it has the workspace of this RDi. L3
takes a configuration of another project with the same port for another plug-in only, if it selects
none of the plug-ins of the workspace of this one, apart from those of the UI tools: the
configurations for videos of IFS Projects and iSphere are in projects of their own and share the
port of their plug-in on purpose (seen in RDi 9.8 with 1.4.3.b001). So `CheckLaunchTool` reads the
other Eclipse Applications with `LaunchFacts.read` like the checked ones; the first version of this
fix read only the checked ones, and its tests of the rules alone did not show it. `CheckLaunchToolTest`
runs `CheckLaunchTool.check` with configurations, as the launch manager returns them. L10 compares
the JRE of `JavaRuntime.computeVMInstall()` with the Java, that the plug-ins require: for a
configuration of PDE only with a JRE of its own (else PDE chooses one after the plug-ins), from the
requirements of `osgi.ee` of the state of PDE, into which it turns
`Bundle-RequiredExecutionEnvironment`, too; for a *JUnit* configuration from the manifests on its
resolved runtime class path. `automaticIncludeRequirements` counts only, if
`org.eclipse.pde.launching` is 3.12 or newer (RDi 9.9). The UI plug-in requires
`org.eclipse.pde.core` only optionally, so that a test instance without PDE resolves it: types of
PDE are allowed only in `PdeBundleCatalog`, which `LaunchFacts.catalog()` creates after it found the
bundle; `CheckLaunchTool` and the classes, that `tools/list` loads, must not refer to PDE (tested:
only `PdeBundleCatalog.class` contains `org/eclipse/pde`, and a test instance without
`org.eclipse.pde.core` lists all tools).

**Names.** A name may belong to several launch configurations, e.g. those of the launch projects of
two versions of RDi in one workspace. `Launches.find()` (`start_launch`) and
`RunTestsTool.findConfiguration()` (`run_tests`) reject such a name with the places of the
configurations instead of taking the first one; `list_launches` marks it. `stop_launch` and the
forwarding of the UI tools count only the running launches and instances of the name: a second
configuration, that does not run, does not stop them, so that a running instance can always be
ended. The texts are in `LaunchNames`, the one of `run_tests` in `RunTestsTool`, because the core
plug-in does not know the UI plug-in.

**Start without a dialog.** `ILaunchConfiguration.launch()` runs the checks of the delegates also
without a build, and each of them asks in a dialog: errors in the projects of the launch (markers of
`org.eclipse.jdt.core.problem` and, for an *Eclipse Application*, of
`org.eclipse.pde.core.problem`), editors with unsaved changes, whether to clear the workspace
(`clearws` with `askclear`), variables like `${string_prompt}` in the arguments and in the workspace
(`location`), and the validation of the plug-ins of PDE. `StartChecks` and `LaunchProblems` check
the first four before the start; `Launches.workspace()` never resolves a `location` with such a
variable. Unsaved changes are those of the file buffers and of the editors of
`IWorkbenchPage.getDirtyEditors()`, which `start_launch` reads in the UI thread: a change on a form
page of the editor of a `MANIFEST.MF` leaves its file buffer unchanged, and RDi asks in the dialog
*Save and Launch*. The projects are those of the internal
`LaunchPluginValidator.getAffectedProjects(ILaunchConfiguration)` of `org.eclipse.pde.launching`
(same signature in RDi 9.6 and 9.9; called by reflection through the bundle, so that the code needs
no access to the internal package), else all plug-in and feature projects; a *JUnit Plug-in Test*
checks all plug-ins of its configuration, too. A workspace, that another process has locked, cannot
be used; `WorkspaceLock` tries the file lock on `.metadata/.lock`, that a running Eclipse holds, and
releases it at once. `LaunchStarter` sets `automaticValidate=false` in a working copy, so that the
validation of PDE opens no dialog, and `clearConfig=true`: the extension registry keeps the names of
`plugin.xml`, translated with `plugin*.properties`, in a cache in the configuration area, which a
change of the properties alone does not renew: the test instance would show the old names.
`-clean` would take longer, and `-Declipse.noRegistryCache=true` does not write the cache, so that
a later start by hand shows the names of an older state. It sets `clearConfig` only, if the
configuration uses the configuration area of PDE (`useDefaultConfigArea`, `true` if missing): PDE
deletes the content of an area, that the developer chose, too. It appends `-nosplash` to the program
arguments, unless they contain it: the splash screen takes the focus from the window of the
developer. The attribute `showSplash` of the configuration does not help, because PDE of RDi 9.6 and
9.9 takes the splash screen from `config.ini` and adds `-showsplash`, unless the program arguments
contain `-nosplash`. It launches a working copy of that copy: PDE saves the configuration, that it
launches, e.g. when it sets a missing `SOURCE_PATH_PROVIDER`, and a copy of a copy saves into the
outer copy in memory, never into the `.launch` file. A plug-in, that does not resolve, is missing in
the test instance then, and nothing in it shows that: Equinox writes a `FrameworkEvent ERROR` with
the reason into the `.log` only for a bundle, that is lazy or shall be started, and translated; a
bundle without activation policy and without dependents, e.g. a help plug-in, only stays
`INSTALLED`. So `start_launch` asks a test instance with the UI tools after the start with
`ui_bundles` and puts its report right after its first sentence (`startedText`); an older instance
without the tool, or one that does not answer within 15 s, gives no report.

**Bundles of a test instance.** `UiBundlesTool` reads the framework with the API of OSGi and of
Equinox (`ManifestElement`), without reflection and without an internal class of PDE, whose
validation would be the alternative (`EclipsePluginValidationOperation`, with another constructor in
RDi 9.9). After the start Equinox has resolved every bundle, that it can: a healthy bundle is
`RESOLVED`, a lazy one `STARTING`, every bundle with a missing requirement stays `INSTALLED`, also
one with the `Eclipse-PlatformFilter` of another platform, which the tool leaves out (tested with
Equinox without a workbench in RDi 9.6, 9.8 and 9.9 during the review of the plan). `BundleStates`
gives each bundle, that did not resolve, its reason: a bundle of `Require-Bundle` without
`resolution:=optional` (or the old attribute `optional=true`) or the host of a fragment, that is
not installed; a requirement of `osgi.ee`, that the `osgi.ee` capabilities of the system bundle do
not meet (Equinox turns `Bundle-RequiredExecutionEnvironment` into such a requirement, several
environments into alternatives); another requirement, e.g. `Import-Package`, for which the error
log may have the reason; or only a required bundle, that did not resolve either. Causes come first.
A required bundle counts as resolved, if one of its versions resolved; version ranges are not
compared.

The launch runs in a job without a scheduling rule (`Job.create`), named after
`Messages.Task_Starting_A`, which the server thread joins until the deadline of the call. RDi
registers the launch before its checks, without a process. If `launch()` does not return in time, a
dialog is open: the tool answers, and `LaunchStarter` keeps the name of the waiting start from then
on, not before, because other calls run during a normal start, until its job ends, so that
`start_launch` rejects a new start, `list_launches` shows it and `stop_launch` names it. It keeps
the name also, when the end of the server interrupts the call, because RDi goes on with the start.
The job catches every `Throwable` of `launch()`, so that it never ends with an error. A launch
without a process after `launch()` means a cancelled dialog. The port comes from the command line of
the process (`TestInstance.ofCommandLine()`, also without `uiTools`), where JDT has resolved the
variables of the VM arguments; before the start it is known only without variables. Without a port,
`start_launch` checks, that the process has not ended. With a port, `PortProbe` sends a GET to
`/mcp` every 0.5 s; any HTTP answer counts (`405`, `401`). The server starts in
`IAgentBridgeStartup.earlyStartup()`, so the workbench is up then, but a dialog may be open, e.g.
the sign-on of a restored editor: `start_launch` therefore asks a test instance with the UI tools
with `ui_snapshot` (`maxNodes: 1`) for its modal shells and names them in its answer.

`Identity` asks the instance at the port for `workspace_info`, reads the JSON after the line, that
names the instance, and compares its `workspace` with the resolved attribute `location` of the
configuration, canonically and without case. Its result is `SAME`, `OTHER` (another workspace, the
token of the command line is rejected, or another program answers with another status than 401 or
no JSON), `REJECTED` (HTTP 401 for the token of the token file: *New Token* may have replaced it
after the start of the instance, or another process has the port), `NO_ANSWER` or `UNKNOWN` (a
workspace is not known). A port, that answers before the start, belongs to another process; so does
one, that answers with `OTHER` or `REJECTED` after the start - then the new launch has no server
(`IAgentBridgePlugin` catches the `BindException`) and is terminated.

**One test instance per plug-in.** Two test instances of one plug-in would load the same classes from
the workspace, and a build for one would change them under the other. `StartChecks` rejects an
*Eclipse Application*, if one runs, whose `.launch` file is in the same project
(`ILaunchConfiguration.getFile()`, which the working copy of `LaunchStarter` has, too) or which has
the same port. The port covers launch configurations of one plug-in in different projects and an
instance, whose server does not answer yet; no port is not the same port. Local configurations have
no file and count as one plug-in. *JUnit Plug-in Tests* are exempt in both directions. The checks and
the start run in `ExclusiveCalls`, so that two sessions cannot start two instances at the same time;
the deadline counts from there, because a start without time left would report a dialog, that does
not exist. Instances of different plug-ins can share plug-ins of the workspace, e.g. the core of
iRPGFormatter: after a build of such a plug-in restart them.

**Clean end.** `StopDecision` decides, how `stop_launch` ends a launch:

* A launch with port and `uiTools`, without `force`, that is not suspended in the debugger and whose
  identity is `SAME`, gets `ui_close` directly at its instance (`ForwardingClient.send()`, not
  `Forwarding`, which wants to know the running instances).
* With `UNKNOWN` it is terminated, so that the workbench of another instance is never closed.

`UiCloseTool` reads the dirty editors and the dirty views, that are an `ISaveablePart` (the *Project
Explorer* is one), in the UI thread. Without any, it closes the open dialogs with `OpenDialogs`,
then passes `IWorkbench.close()` with `asyncExec` and answers at once.

* `close()` asks nothing, also not with *Confirm exit when closing last window*, which a new
  workspace has on. But it waits in an event loop for running operations: with the connect of RSE,
  whose progress dialog *Progress Information* waits for the sign-on *Enter Password* (both modal
  children of the workbench window), it never returns, and the test instance runs on. That is why
  the dialogs are closed first.
* `OpenDialogs` closes the modal shells with `Shell.close()`, the children before their parent: a
  JFace dialog answers the event `Close` with *Cancel*, but returns *OK*, if its shell is only
  disposed together with its parent. The cancelled connect ends, its progress dialog closes, and the
  process ends after 3 to 5 s, also with an open native dialog. Shells, that are not modal, e.g. the
  workbench windows and the hidden shells of E4, stay.

The outcome of `ui_close` decides the rest:

* An answer without error, or a connection, that breaks after sending (the server may stop before it
  answers), means waiting for `ILaunch.isTerminated()`.
* Unsaved parts mean rejecting (`CloseResult.isUnsaved()` finds the start of its text also after the
  line of a forwarded result).
* Any other outcome and the end of `timeoutSeconds` mean `ILaunch.terminate()`, with a reason in own
  words: the texts of the forwarding, e.g. *still starting?*, do not fit, after the instance
  answered `workspace_info`. `stop_launch` says, when the process still runs 10 s after
  `terminate()`.

RDi 9.6 logs *The workspace will exit with unsaved changes in this session* at almost every end of
the workbench (a terminated instance does not), and the next start logs *The workspace exited with
unsaved changes in the previous session* (both code 10035). Neither means, that `ui_close` lost
changes.

**Hot code replace.** `HotCodeReplace` registers one `IJavaHotCodeReplaceListener`
(`JDIDebugModel.addHotCodeReplaceListener`), when `start_launch` starts in debug mode or
`list_launches` runs, and keeps the last result per debug target in a `WeakHashMap`; results within
2 s belong to one replacement, e.g. obsolete methods and success, and each kind is named once. The
events arrive before `get_problems` returns. A change of the hierarchy fails, and JDT opens its
dialog in the RDi, that holds the debug launch. `Launches` reports a suspended thread of the debug
targets.

### Build tools

`run_ant` and `build_site` implement `IMcpTool` directly: they run in the RDi, in which the
developer works, and need no test instance. `BuildToolSupport.check()` rejects a call, if an Ant
build runs (`AntRunner.isBuildRunning()`) or if any editor has unsaved changes: at the start of an
Ant launch configuration RDi asks in a dialog, whether to save them, also for a project without a
nature.

**A run of Ant.** `AntRun` starts a working copy of the launch configuration with the target, in the
background and with `-noinput` and `-logfile`. The job, that waits for the end, must not have a
scheduling rule: `eclipse.refreshLocal` waits for the rule of the workspace in the thread of the
build, and both would wait for each other. How a build ended, neither the exit value (always 0) nor
the output (translated) tells:

* A failed build writes an error of the plug-in `org.eclipse.ant.launching` to the log, before its
  process ends. The listener is `Platform.addLogListener()` and compares `IStatus.getPlugin()`. RDi
  9.9 writes an error of `org.eclipse.ant.core` at every build, because Java 21 lets nobody set a
  security manager.
* A cancelled build has a process, which is the progress monitor of the build and is cancelled.
* In a separate JRE there is neither, so that `AntConfigurations` rejects such a configuration.

A variable, that asks for a value, e.g. `${string_prompt}`, opens its dialog in
`ILaunchConfiguration.launch()`, which returns only, when the dialog is closed: no timeout applies,
and the other exclusive tools wait. `AntConfigurations` rejects it with
`StartChecks.checkPrompt()`, like `start_launch`, and also looks into the values of the variables
of the preference page *Run/Debug > String Substitution*, which `start_launch` does not.

`ILaunch.terminate()` cancels the build only between two tasks: the current one goes on. The Ant of
RDi 9.6 does not know `-noinput`, writes a line about it, which `AntOutput` removes, and waits in
the task `input` for an answer in the console, without an end; in RDi 9.8 and 9.9 the task fails.

**Build Site.** PDE has no API for it, so `SiteBuild` creates `SiteBuildOperation` of
`org.eclipse.pde.internal.core.exports` by reflection, like `BuildSiteAction` of PDE; the class is
the same in RDi 9.6, 9.8 and 9.9, and the job opens no dialog. `BuildSiteTool` refreshes the projects
first and waits for the automatic build, because PDE knows the versions, that an Ant target wrote,
only then. *Build Site* does without a message, what the tool checks or rejects:

* It leaves out a feature, that has no project of the version of the `site.xml`, and packs the
  installed plug-in of RDi instead of one, whose project is closed: `SiteContents` reads the files
  from disk and names everything without an open project.
* It packs one of several open projects of a plug-in. When the version of the second project went
  back from 1.1.0 to 1.0.0, the build failed, and with it every later one until RDi ended, even with
  this project closed (executed in RDi 9.6): `SiteContents` rejects several projects.
* It keeps the jars of an earlier build: `SiteFolder.getBuiltFiles()` must find none.
* It packs a class with a compile error, whose methods then throw *Unresolved compilation problem*.
  The status of the job does not tell it, but `hasAntErrors()`. `SiteFolder` looks for the text in
  the classes. The compiler translates it, so `CompileErrorTexts` takes it from the messages of JDT
  of this RDi.
* It writes `logs.zip` not every time: the result names it only, if it is newer than the start.

### Tools

`IAgentBridgePlugin.createTools()` collects the tools, whenever the server starts: first the tools
of iAgentBridge, then the tools of the extension point `de.tools400.iagentbridge.core.plugin.tools`
(`schema/tools.exsd`), which `ContributedTools` creates. `ToolCollection` leaves out a tool, whose
name is invalid or already taken, or that fails to return its name, description or input schema of
type `object`; `ContributedTools` leaves out a tool, that cannot be created or does not implement
`IMcpTool`. Their errors go to the error log, so that one faulty plug-in does not stop the server.
The info message of the start lists the names of the tools.

The instructions, that `initialize` returns, are `IAgentBridgePlugin.INSTRUCTIONS`, followed by
those of the element `instructions` of other plug-ins. `ContributedTools` reads their files after
all tools, as UTF-8 without a byte order mark; `ToolCollection.addInstructions()` turns the line
ends into `\n`, removes the white space at the start and the end, and leaves out a text, that is
empty, the second one of a plug-in, and the one of a plug-in, of which no tool was added; such
errors and a missing or unreadable file go to the error log. `getInstructions()` joins the texts
ordered by the IDs of the plug-ins, each after an empty line. The text of the core has a budget of
600 characters and the one of the UI plug-in 1400: together they fit also into the 2048 characters,
that older versions of Claude Code read, see *Instructions* in [EXTENDING.md](EXTENDING.md#4-rules).

The package `de.tools400.iagentbridge.mcp` is exported with `uses:="com.google.gson"`, because
`IMcpTool` has Gson types in its methods: a plug-in with a tool then gets the same Gson as
iAgentBridge, although RDi 9.6 has two versions of it. Only `IMcpTool`, `McpToolResult`,
`ToolArguments` and `ToolJobs` are API, see [EXTENDING.md](EXTENDING.md). `ToolJobs` is API, because
every tool, that runs a job, needs to wait for it like the tools of iAgentBridge; the other helpers
of the package `tools`, e.g. `WorkspaceFiles`, stay internal.

### Adding a tool

1. Implement `IMcpTool`: name, description for the agent, JSON schema of the arguments and
   `execute()`. Throw an `IllegalArgumentException` for invalid arguments.
2. Add the tool to `IAgentBridgePlugin.createTools()`.
3. Write its help page in English and German, `html/reference/<tool>.html` and
   `nl/de/html/reference/<tool>.html` of `iAgentBridge Help Plugin`, and add it to
   `toc/toc_reference.xml`, `nl/de/toc/toc_reference.xml` and the list of tools in
   `reference/tools.html` of both languages.

A tool, that belongs to another plug-in, e.g. to iRPGFormatter, lives in that plug-in or in a
plug-in of its own and uses the extension point, see [EXTENDING.md](EXTENDING.md).

## Tests

The tests in `eclipse/iAgentBridge JUnit` use no Eclipse types, except `WorkspaceInfoToolTest` and
`LaunchStartTest` with proxies in place of a project and a launch configuration; run them with *Run
As > JUnit Test* or with the launch configuration `iAgentBridge JUnit` in
`eclipse/iAgentBridge JUnit/launches`, also with `run_tests`; those of `eclipse/iAgentBridge UI JUnit`
with `iAgentBridge UI JUnit` in its folder `launches`. Since its fix pack 9.8.0.5 RDi 9.8 has an
`org.eclipse.core.runtime` (3.24.101), that IBM signed, while `org.eclipse.equinox.common`, which has
classes of the same package, is signed by the Eclipse Foundation; Java refuses to load classes of one
package with different signers, so a plain JUnit test, that loads `org.eclipse.core.runtime.Plugin`,
e.g. through `DebugPlugin`, ends there with a `SecurityException`. `SignedPackages` (one copy in each
test project) skips such tests with the reason: in RDi 9.8 the tests of `LaunchStartTest` and those of
`LaunchStarterTest` and `CheckLaunchToolTest`, that use a proxy of a launch configuration, are
ignored. They run in RDi 9.6 and 9.9, and in RDi 9.8 as *JUnit Plug-in Test*. The fragment
`iAgentBridge UI JUnit` requires `org.eclipse.e4.core.di` and imports `org.osgi.service.event`: without
them `PlatformUI` cannot load in the plain JUnit launch of RDi 9.8 and 9.6, which `UiDropToolTest` needs
for the journal of an action.

| Test | Checks |
|---|---|
| `McpHttpServerTest` | the server on a free port with raw HTTP requests, because `HttpURLConnection` drops the header `Origin`; a concurrent tool beside exclusive ones, that run and wait, exclusive tools one after the other, the end of the server, which interrupts them, and the answer to a call, whose tool was interrupted |
| `McpDispatcherTest` | the messages of the protocol: `initialize`, `ping`, `tools/list`, `tools/call`, notifications, errors and which of them go to the error log |
| `McpToolResultTest` | the JSON of results with images |
| `ToolArgumentsTest` | the arguments of the tools |
| `ToolCollectionTest` | which tools the server accepts: names, descriptions, input schemas, duplicate names and tools, that fail to describe themselves; and the instructions: order, empty line, line ends, texts left out |
| `InstructionsBudgetTest` | that `IAgentBridgePlugin.INSTRUCTIONS` keeps within 600 characters |
| `ServerSettingsTest` | port, server name and `serverEnabled` from the preferences and the system properties |
| `ClientCommandsTest` | the name of the server and the command for Claude Code |
| `CleanUpProfileNamesTest` | the description of the clean-up profile of a project |
| `FormatterProfileNamesTest` | the description of the formatter profile of a project |
| `ProblemReportTest` | the result of `get_problems`: order, severity filter, counts, cut and JSON |
| `TestRunReportTest` | the result of `run_tests`: counts, ends, cut, filter of the stack traces, ignored tests with a reason and JSON |
| `WorkspaceInfoToolTest` | the kinds of projects of `workspace_info`, also of one, that opens or closes right now |
| `RunTestsArgumentsTest` | the input schema of `run_tests`: what `maxFailures` limits |
| `RunTestsToolTest` | the text of `run_tests` for a name of several launch configurations |
| `LaunchStartTest` | the start of `run_tests` with a launch, that waits for a dialog: timeout, late answer, answer in time, cancellation, failures, also late ones for the error log; and the check of PDE, that is turned off |
| `ProjectDirectoriesTest` | the search of `import_projects` in temporary directories |
| `ImportReportTest` | the result of `import_projects` |
| `ProjectStateReportTest` | the result of `open_projects` and `close_projects` |
| `CheckNLSMessages` | that `messages.properties` and `messages_de.properties` have exactly the keys of `Messages`; its launch is in `eclipse/iAgentBridge JUnit/launches` |

Tested by hand with a test instance, because they need RDi: the build and the markers of
`get_problems`, the launch and the events of JDT of `run_tests` with test projects with green, red
and hanging tests, the import of `import_projects`, open and close with references, unsaved changes
and editors, the comparison of `format_java` with *Source > Format*, and the clean of
`clean_projects` with referenced projects.

The tests in `eclipse/iAgentBridge UI JUnit` use no Eclipse types either.

| Test | Checks |
|---|---|
| `SnapshotWriterTest`, `MnemonicsTest` | the text of a snapshot from a model, an open native menu, an open message box and the prepared answers of `ui_file_dialog` and `ui_message_box` included |
| `LocatorBuilderTest` | the text of a snapshot, the locators by the rules of SWTBot, also of labels and groups and of the tool item `viewMenu()`, and their resolution |
| `ScopeTest` | the scopes |
| `WorkbenchScopeFinderTest` | the rule, that only the first of several parts with the same scope gets it |
| `WorkbenchStateBuilderTest` | the name of a view in a snapshot: its ID, if its plug-in is not installed |
| `JournalTest` | the journal and `PendingFailures` |
| `JournalExportTest`, `UiScriptTest`, `UiJournalToolTest` | the journal as a script and as text, the steps on a native menu without a locator, the field `rendering` only in a script with images, the style of a mark unchanged in the script, an image with a mark of a widget without a locator, the target of `ui_drop` as an object and a drop on a target without a locator, the paths of `ui_file_dialog` relative to the script, and the files of `ui_journal` |
| `SwtBotCodeTest` | the journal as SWTBot code: the code of every tool, scopes, `withId`, labels and groups, the view menu, the helper methods and imports, the comments for what SWTBot cannot do, native menus, `ui_file_dialog`, `ui_message_box` and `ui_drop` included |
| `SwtBotHelperCopiesTest` | that the helper methods in `PreferencesUiToolsTest` of the SWTBot test project, which RDi compiles, are the code of `SwtBotCode`, apart from line breaks and blanks |
| `ExpectationTest`, `UiExpectToolTest` | the checks of `ui_expect`, also of the weights of a sash |
| `SashWeightsTest`, `UiResizeToolTest` | the weights of `ui_resize`: a movement in pixels as weights with two and three areas, the limit of 20 px, the argument `weights`, exactly one of `weights`, `position` and `by`, and the weights in place of pixels in the journal |
| `DropOperationsTest`, `DragAndDropTest`, `UiDropToolTest` | the drag and drop of `ui_drop` with a `DragSource` and `DropTarget`s of SWT in a shell outside of the screen, that is never shown: the rules of the operations against `DND.DROP_*`, the order and the fields of every event, a drop on a label without `DropTarget` (its parent takes it), on a child with one, on a disabled child, on a row, a tree item and a table, the location before, on and after of a `ViewerDropAdapter`, no `DragSource`, no `DropTarget` up to the shell, a point outside, the veto target without transfer of finding F1, no common operation, `dragEnter` refuses and `dragOver` accepts, the refusals in `dragOver`, `dropAccept` and `drop`, no start, keys, whose operation source and target do not allow together, a source, that refuses or gives no data, `LocalSelectionTransfer` and `EditorInputTransfer`, the COM objects of the source as before the drop, a source disposed during the drop, the selection of the source, no `SWT.DragDetect` and no `MouseDown` of a `StyledText` source, the drag image, that is released, except in RDi 9.6 after no start, and the exception of a listener without and with the handler of RDi 9.8; the arguments of the tool, the target in the journal and its results, also for a listener, that failed |
| `DragAndDropLikeSwtTest`, `DragAndDropDisposedSourceTest` | the data and the events of a drop like from the real `DropTarget` of SWT, whose package private COM callbacks `DragEnter`, `DragOver`, `Drop` and `DragLeave` get the real `IDataObject` of the `DragSource` (without `DoDragDrop`): 13 transfers, that RDi uses, each with `doit` false, data `null`, valid data, data of another type and a listener, that reads the data itself with `nativeToJava` in `dragOver`, skipped with the reason, where the test cannot create the transfer; a listener of the target, that disposes the source in `dragEnter`, `dragOver`, `dropAccept` or `drop` and reads in the same or a later event or not, in RDi 9.6 skipped after a dispose in `dragEnter` or `dragOver`, where the `DropTarget` itself fails |
| `ReplayStepTest`, `ReplayRunnerTest` | the steps and the flow of `ui_replay` with an environment of the test, the result per script, the scripts, that the JUnit runner skips, the marks of a step, the check of the language and the rendering of a script with images, the result of `screenshots: "check"` per image and in the line `Images`, and the isolation: the resets with the script, that left the state, the objects left behind, a reset, that fails, objects, that cannot be read, and a run without isolation; the native menu, that a failed script left open; a step of `ui_file_dialog` and its relative paths, a step of `ui_message_box`, and the answers of both, that are forgotten after every script and fail a passed script, if one is left; a step of `ui_drop` with its target and the arguments of its tool |
| `ImageComparisonTest` | the comparison of an image with its file: the same pixels, transparent pixels, another size, the pixels, that differ, by widget - the last area, that contains them -, at most five widgets, areas outside of the image and the pixels outside of all areas |
| `StableImageTest` | the stable image with a clock of the test: the wait for the jobs, at most 1 s, two pictures, that are the same, a picture, that changes once, the last picture after 2 s with its hint and a failed picture |
| `WorkspaceObjectsTest` | the objects of the isolation: no difference, the new and the missing objects in their order and a kind, that one side does not have |
| `UiScriptPlayerTest` | the scripts of a folder and the result of a script for the JUnit runner: passed, failed, stopped, skipped, the late failures with the names of their scripts, images, the objects, that scripts left behind or that could not be read, and the default of the isolation |
| `UiReplayToolTest` | the arguments and files of `ui_replay`, also `screenshots` with `true`, `false` and `"check"`, `isolation` and its default and the internal argument `checkImage`, the time, that a look, the snapshot and the closing wait for the UI thread, that the test instance has a tool for every step of a script, and that writing to the error log outside of a platform does not fail |
| `UiScreenshotToolTest` | the arguments of `ui_screenshot`, also `titleBar` and `mark`, the color of the title bar from the call, the forwarding RDi or the preferences, the decision about the title bar and its fallback, the rendering in the result, what the journal records of them, a path of Git Bash from the journal to the replay, the text of a size, that Windows limited, the error of such a size for an image for the documentation, the result, when the copy of an image could not be saved, the comparison of an image with a PNG file, a missing file and a file, that is no image, and `width` and `height`, that `file` requires |
| `UiArgumentsTest`, `ScreenshotFilesTest`, `ImageScalerTest` | the arguments, the files and the scaling of the screenshots |
| `WindowImageTest` | the image of a window: the cut borders, the border with the round, transparent corners and the part inside it, the comparison with the image of the controls and its limits, and the pixels of the labels taken from it |
| `WindowPainterTest` | the color of a title bar as COLORREF of Windows, the values of `WM_UPDATEUISTATE`, that hide the keyboard cues and show them again, and when the focus, that an image took away, goes back |
| `MarkAreaTest` | the area of a mark by the kind of the widget, the visible text on pixels, an empty field, the part, that the parents show, also below the header of a table or a tree, the frame with `padding` and line within the image or inside the border of a window, no frame outside of it |
| `MarkStyleTest` | the style of a mark: the defaults, reading and checking color, line width, radius and padding, the order of mark, preferences and default, what the journal writes, the preferences as `R,G,B` in both directions, and the limited arc |
| `ImageWidgetsTest` | the areas of the widgets of an image with real widgets in a shell outside of the screen: the frame of the shell, the control in front of another, the rows of a scrolled tree below its header, the tabs, and their order |
| `PixelRectTest` | a rectangle moved into the coordinates of another control, its text |
| `WholeNumberTest` | the text of a spinner of the page *UI tools*: a whole number within the range, without trimming it |
| `ImageLanguageTest`, `RenderingTest` | the language of the path of an image and the values, on which the look of an image depends |
| `CommandLineTest` | the command line of a test instance |
| `ForwardedResultTest`, `ForwardingTest` | the result and the decisions of the forwarding: `instance` missing or unknown, another instance alone, two with the same port, two running with the same name |
| `InstanceCallsTest` | the calls for one test instance: a call behind a long one is not sent, the next one runs after it, one for another instance does not wait |
| `ForwardingClientTest` | the forwarding against a real `McpHttpServer`: image, wrong token, closed port, timeout, a call to itself, a POST sent only once and the kinds of outcome |
| `UiThreadTest` | `UiThread.act()` and `read()` with a thread of its own in place of the UI thread: an action, that ends, opens a dialog, runs too long, or never runs; code, that is skipped after the deadline or ends after it and gives its result to the consumer; the text of a stack and its cut |
| `KeyParserTest`, `ItemPathTest`, `WaitConditionTest`, `LpexLinesTest` | the keys, paths, conditions and the lines of `ui_lpex` |
| `AbstractActionToolTest` | the flow of an action without a display: failures of earlier actions, a failing snapshot, the guard for the foreground, an action or a wait, after which the display has ended, an action or a step, that does not return, with and without a dialog of its own, and one, that ends meanwhile, the number of the journal in the first line, calls of `ui_replay`, that are not recorded, the refusal while a native menu is open and the result after an action, that opened one; a dialog, that took an answer of `ui_file_dialog`, and one of the other kind, which fails the action, a message box, that took an answer of `ui_message_box`, and one, whose answer does not fit, which fails the action, and the native dialog, that an action, that has not returned, names with its text; also `ui_wait` with a check and a snapshot of the test in place of the display |
| `DialogAnswersTest` | the answers of `ui_file_dialog`: their order, the file names and the filter path, multiple selection, Cancel, a file to replace and a missing one, an answer of the other kind and several files without multiple selection, which cancel the dialog, `clear`, the checks of an answer and two threads |
| `DialogWeaverTest` | the weaver: the changed `FileDialog`, `DirectoryDialog` and `MessageBox` of the running RDi link in a class loader, that defines only them, their answers, which leave the note in `OPEN_KEY` alone, the `Integer` answer of a message box as `int`, the note of the dialog, while `open$native()` runs, and its reset, also after an exception, with `WovenOpenProbe` and `WovenIntOpenProbe`, classes with `String open()` and `int open()`, that are changed like the dialogs, the checks of a class, the states after weaving and linking, each class with its own, a change, that fails, a `VerifyError` at the link, no ASM and the one registration |
| `MessageBoxAnswersTest` | the answers of `ui_message_box`: their order, the check of the text, a button, that the box does not have, and the button, that does nothing, the description of a box with a cut message, `clear`, the checks of an answer and two threads |
| `MessageBoxesTest` | the buttons and the icon of a real `MessageBox`, that is not opened, for every set of buttons and for the styles, that show one OK, the values of the buttons, and the function, that answers a box |
| `UiMessageBoxToolTest` | the arguments of `ui_message_box`, the answers and what the journal records, the queue apart from `ui_file_dialog`, `clear`, the error without the weaver and the schema |
| `NativeDialogsTest`, `ShellLockTest` | the native dialog, that counts as open: the registered one before the noted one; its title, none, if it is empty; its description, a message box with its text; a noted one blocks all shells, and the reason names a dialog without title without one and a message box, registered or noted, with its text |
| `UiFileDialogToolTest` | the arguments of `ui_file_dialog`, the answers and what the journal records, `clear`, the error without the weaver, the texts of it, that `ui_message_box` shares, and the lines about the dialogs in the result of an action |
| `UiToolsTest` | single tools without a widget, among them the argument `instance` of every UI tool, the arguments of the launch tools, their rejection in a test instance, `nativeMenu` of `ui_menu` and `ui_key`, the error log of a file, the result of `ui_screenshot` without the image and the place of the report of `ui_bundles` in the result of `start_launch` and the report behind the line, that the forwarding puts before it, the result of `check_launch`, the text of a busy UI thread, and the native dialogs and the tools, that answer them, in the descriptions |
| `ToolLocksTest` | which calls the tools wait for: a UI tool and `stop_launch` without `force` for those of their test instance, `start_launch` for the exclusive ones, and that its time starts after that |
| `UiMessagesTest` | that both languages have the keys of `Messages` |
| `BundleStatesTest` | the report of `ui_bundles`: reasons, order, versions, the system bundle, the states of a name and the names of the execution environments |
| `ErrorLogTest` | the parser and the report of the error log: sessions, child entries, empty lines, continuation lines, severities, filters, cuts, a long stack trace |
| `LaunchConfigurationRulesTest` | the rules L1 to L10 of `check_launch` with a catalog of bundles, also `automaticAdd`, `automaticIncludeRequirements`, features, the port of one plug-in in several projects and the order |
| `CheckLaunchToolTest` | `check_launch` from the launch configurations, as the launch manager returns them, to the report: L3 with the selection of the other configurations |
| `LaunchFactsTest` | the selection of a configuration: the defaults of PDE for missing attributes, `automaticIncludeRequirements` |
| `JavaVersionsTest` | the versions of Java of JVMs, execution environments and filters of `osgi.ee` |
| `LaunchRulesTest` | the checks before a start, also which instance belongs to the same plug-in, the lock of a workspace, the decisions of `stop_launch`, the texts for a name of several configurations or running launches and the result of `ui_close` |
| `IdentityTest` | `Identity` against a real `McpHttpServer` |
| `HotCodeReplaceTest` | the text of the results of hot code replace |
| `LaunchStarterTest` | the attributes and the program arguments of a start (`-nosplash`), and that a start waits for a dialog only after its deadline or after the end of the server |
| `AntRunTest` | the arguments of Ant, the list of the launch configurations for an unknown name, the launch configurations that cannot run, and the output: the line about `-noinput`, a long output with its end and its warnings |
| `UpdateSiteTest` | the contents of an update site from files of the test: versions, a feature in a feature, missing projects, several projects of a plug-in, broken files; the files of a build: missing jars, classes with compile errors in English and German, the logs of an earlier build |
| `OpenDialogsTest` | which dialogs count as opened by an action, with shells outside of the screen: a new one, one, that was open before, a popup, a native dialog and a noted file dialog with `SWT.SHEET`, and the description of a new native message box |
| `ListenerFailuresTest` | the failures of an action with the commands of a `CommandManager` of the test, executed like a menu item of the workbench: a command, that is not enabled, has no handler, is not defined or whose handler failed with a cause, the first of two, a command, that runs, commands of another thread, of a nested event loop and while a native dialog is open, the exception of the action, which comes first, no display, and the exception of a listener with and without the handlers of RDi 9.8 |
| `HintsTest` | `Hints.after()` |
| `SwtHintsTest`, `LaunchHintsTest` | the error texts with their hints, that are built in code with widgets or launches |
| `UiInstructionsTest` | the file of the instructions: at most 1400 characters, the rules, `ui_guide` and all of its topics, lines of at most 100 characters, no plug-in name and no port, ASCII only |
| `UiGuideTest` | the topics of `ui_guide`: at most 4000 characters, the three questions, the rules of the scripts and images, only names of tools, that exist, lines of at most 100 characters, no plug-in name and no port, ASCII only |

Most of them lie in the package `de.tools400.iagentbridge.ui.test`. Those, that call package visible
methods and classes, lie in the package of the plug-in, that they test: `AbstractActionToolTest`,
`UiToolsTest`, `ToolLocksTest`, `UiScriptPlayerTest` and the tests of the tools `ui_drop`, `ui_expect`,
`ui_file_dialog`, `ui_journal`, `ui_message_box`, `ui_replay`, `ui_resize` and `ui_screenshot` in
`de.tools400.iagentbridge.ui.tools`,
`InstanceCallsTest` in `de.tools400.iagentbridge.ui.forwarding`, `HotCodeReplaceTest`,
`LaunchStarterTest` and `LaunchHintsTest` in `de.tools400.iagentbridge.ui.launches`, `AntRunTest`
and `UpdateSiteTest` in `de.tools400.iagentbridge.ui.builds`, `OpenDialogsTest`,
`NativeDialogsTest`, `ShellLockTest`, `SwtHintsTest`, `WindowPainterTest`,
`WorkbenchScopeFinderTest`, `WorkbenchStateBuilderTest`, `DialogWeaverTest` with `WovenOpenProbe`
and `WovenIntOpenProbe`, `MessageBoxesTest`, `DragAndDropTest`, `DragAndDropLikeSwtTest`,
`DragAndDropDisposedSourceTest` and `ListenerFailuresTest` in `de.tools400.iagentbridge.ui.swt`.

Tested by hand with a test instance: the widgets themselves, the events of the actions, the scopes
of views and editors, the replay, the forwarding from the RDi, in which you work, the screenshots,
the start and end of launches with hot code replace, two test instances of different plug-ins with
two sessions, a `stop_launch`, that waits for a `start_launch` of the same instance, and `run_ant`
and `build_site` with sample projects: a good and a failed build, a timeout, unsaved changes and
compile errors, and `ui_file_dialog` with the dialogs *Import > Archive File*, *Export > Archive
File*, *Open File* and *Existing Projects* and once with the real dialog, and the real dialogs with
`SWT.SHEET` of *Export > Archive File* and *Existing Projects* in RDi 9.6, 9.8 and 9.9: the
snapshot, the refusal of an action and "a dialog is open"; `ui_message_box` with the Yes/No box of
*Customize Perspective* for an item of an unavailable action set in RDi 9.6 (de, en) and 9.9 (de):
`NO`, `YES`, answers that do not fit (a missing button, a missing `text`), a file answer beside it,
and the real box with `SWT.SHEET` without an answer; `ui_drop` in RDi 9.6 (de, en), 9.8 and 9.9
(de) with `ui_replay` and scripts written by hand, because the installed version does not know the
tool: a file of the *Project Explorer* onto a folder and back (`MOVE`) and onto a label without a
drop target (the error with the drop targets of the shell); `ResourceTransfer` is not measured, the
*Project Explorer* chooses `LocalSelectionTransfer`. The scripts `file-dialog-de.json` and
`message-box-de.json` of `iAgentBridge UI Tests` check, that the JUnit runner answers a file dialog
and a message box. The JUnit runner runs with the launch configuration `iAgentBridge UI Tests (de)`,
the SWTBot tests with `iAgentBridge UI SWTBot Tests (de)`, in RDi 9.6, 9.8 and 9.9 with `run_tests`
or *Run As* - the SWTBot tests only, when nobody works at the computer, see [SWTBot
tests](https://tools-400.github.io/iagentbridge/help/html/tutorials/swtbot_test.html);
`PartScopesTest` writes the locators, that it compared, into `part-scopes-report.txt` in the
workspace of the test, which stays until the next run.

Outside of RDi, compile with the ECJ of RDi 9.6 against all bundles of
`C:\IBM\RDi_096\configuration\org.eclipse.equinox.simpleconfigurator\bundles.info`, copy the
`messages*.properties` into the output and run `org.junit.runner.JUnitCore` with the same bundles
and JUnit and Hamcrest on the classpath: besides Gson and `org.eclipse.osgi` (for `NLS`), the tests
of the UI plug-in load classes of SWT.

A test with a real client: start an `McpHttpServer` with a test tool and let Claude Code call it
with a configuration file of its own, without changing the configuration of the user:

```powershell
claude -p "Call the tool echo of the MCP server test." --mcp-config mcp-test.json --strict-mcp-config --allowedTools mcp__test__echo
```

`mcp-test.json` contains the server with `"type": "http"`, its `url` and the `Authorization`
header.

Whether an agent reads `ui_guide`, shows the same way: an `McpHttpServer` with the real instructions
and descriptions of all tools, `ui_guide` with its files and fixed answers for the others, where
`workspace_info` names the plug-in of the request. Each request runs three times in a new session,
e.g. "Test the changed dialog", a change of a dialog without a word about a test, "Open the local
source", "Renew the image" and a question, that has nothing to do with RDi. Expected is the topic of
the request before the first UI tool, and no call for the last one. `--setting-sources project`
keeps the `CLAUDE.md` of the user out of it.

## Translations

The texts for the user are in English and German; the locale of RDi decides:

* `messages.properties` and `messages_de.properties` of the classes `Messages` of the packages
  `de.tools400.iagentbridge` and `de.tools400.iagentbridge.ui`: the preference pages and the names
  of the jobs, that the view *Progress* shows;
* `plugin.properties` and `plugin_de.properties` of the core plug-in, the UI plug-in, the test
  runner and the help plug-in: the names of the bundles, of the preference pages and of the
  extension point;
* `feature.properties` and `feature_de.properties` of the three features: the description, the
  copyright and the license, that the installation shows;
* the pages of the help in `iAgentBridge Help Plugin`: English in `html/` and `toc/`, German in
  `nl/de/html/` and `nl/de/toc/`.

What the agent reads is in English only: the descriptions and input schemas of the tools, their
results and error texts (string constants with `//$NON-NLS-1$`), and the instructions
(`IAgentBridgePlugin.INSTRUCTIONS`, `instructions/ui-tools.txt` and the topics in
`instructions/guide` of the UI plug-in). The topic `test` tells the agent to ask the developer in the
developer's language, see *Instructions and guide* in [UI tools](#ui-tools). The messages of the server in the view *Error Log* are English, too.
`CheckNLSMessages` and `UiMessagesTest` check the keys of both languages against the classes
`Messages`.
