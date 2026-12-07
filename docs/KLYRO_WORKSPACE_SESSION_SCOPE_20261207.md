# Workspaces: session navigation, not process isolation

| Journey | Gap | Corrected contract |
| --- | --- | --- |
| Terminal header and overflow | All sessions appeared regardless of active workspace | Only the active workspace’s tabs and activity |
| Optional session drawer and tab actions | Hidden sessions could still appear or retain a stale action | Same scoped projection; close and rename stay attached to their own tab ID |
| Choose a workspace | Active project changed without changing the displayed shell | Restore the last existing tab from that workspace; empty workspace displays Home |
| Home resume and Plugins report | A session from a different workspace could be offered to resume | Resume and workspace report follow the active scope |
| Open a tab from the Workspaces overview | Selecting a PTY could leave the current workspace label behind | Select its owning workspace before opening; failed persistence leaves current scope intact |
| Create a workspace or finish a slow launch | New workspace could show a previous shell; a late completion could steal focus | Start in the captured workspace, don’t steal focus after switching; reject renamed/deleted targets |
| Close or move the active tab | The replacement could come from a different workspace | Choose a surviving tab from the same workspace, or show the empty state |
| Delete a workspace | Implicit navigation could point at a former owner | Reassign its sessions to General; never close those sessions |
| Capacity | A local tab count must not hide a global cap | Eight sessions globally, even when only one workspace’s tabs are visible |
| Rotation or process death | Retained tabs and restarted processes are distinct | Rotation uses the existing ViewModel; real process death does not pretend to restore PTYs |

The Workspaces overview intentionally shows all projects and can open a tab explicitly. Membership is process-local with the corresponding PTY. Workspaces do not add filesystem or shell privileges or sandbox commands. The Android regression suite covers two-workspace header rendering with capacity, remembered focus, close/move/delete, and a late attachment. Physical ARM64 PTY validation is separate.
