# Project workspaces

1. Place an existing project inside Klyro's private `~/projects/` directory.
2. In Workspaces, create or rename an entry to `projects/Oryn`, using the actual
   capitalization. The list shows **Oryn** with a project label; editing shows the full path.
3. Create two sessions in that workspace and run `pwd` in each. Both should start at
   `$HOME/projects/Oryn`. The workspace used by a running shell does not change its current directory.
4. Switch to a conventional workspace such as **Notes**. A new session starts in `$HOME`.
5. Try a missing project: the session should not open, the message should name
   the missing folder, and existing sessions should remain usable.

The workspace controls the starting directory, not a filesystem sandbox. No project folder
is created automatically, and no existing session receives a command. The former
**Prepare project** dialog is no longer part of the workspace flow.
