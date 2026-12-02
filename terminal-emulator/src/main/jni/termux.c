#include <dirent.h>
#include <fcntl.h>
#include <errno.h>
#include <jni.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#ifdef __linux__
#include <sys/prctl.h>
#endif
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

#define TERMUX_UNUSED(x) x __attribute__((__unused__))
#ifdef __APPLE__
# define LACKS_PTSNAME_R
#endif

static int throw_runtime_exception(JNIEnv* env, char const* message)
{
    jclass exClass = (*env)->FindClass(env, "java/lang/RuntimeException");
    (*env)->ThrowNew(env, exClass, message);
    return -1;
}

/* execve expects UTF-8, not JNI's modified UTF-8 (which breaks emoji paths). */
static char* utf8_string(JNIEnv* env, jstring value)
{
    jclass type = (*env)->GetObjectClass(env, value);
    if (!type) return NULL;
    jmethodID encode = (*env)->GetMethodID(env, type, "getBytes", "(Ljava/lang/String;)[B");
    jstring charset = (*env)->NewStringUTF(env, "UTF-8");
    jbyteArray bytes = (encode && charset)
            ? (jbyteArray) (*env)->CallObjectMethod(env, value, encode, charset) : NULL;
    if (charset) (*env)->DeleteLocalRef(env, charset);
    (*env)->DeleteLocalRef(env, type);
    if (!bytes) return NULL;
    jsize size = (*env)->GetArrayLength(env, bytes);
    char* result = malloc((size_t) size + 1);
    if (result) {
        (*env)->GetByteArrayRegion(env, bytes, 0, size, (jbyte*) result);
        result[size] = 0;
        if (memchr(result, 0, (size_t) size)) {
            free(result);
            result = NULL;
            throw_runtime_exception(env, "NUL in subprocess string");
        }
    } else {
        throw_runtime_exception(env, "Cannot allocate UTF-8 subprocess string");
    }
    (*env)->DeleteLocalRef(env, bytes);
    return result;
}

// The synthetic signed-device test reads these static names from its kernel trace.
static void startup_stage(int enabled, const char *name) {
#ifdef __linux__
    if (enabled) (void) prctl(PR_SET_NAME, name, 0L, 0L, 0L);
#else
    (void) enabled; (void) name;
#endif
}

static int create_subprocess(JNIEnv* env,
        char const* cmd,
        char const* cwd,
        char* const argv[],
        char** envp,
        int* pProcessId,
        jint rows,
        jint columns)
{
    int ptm = open("/dev/ptmx", O_RDWR | O_CLOEXEC);
    if (ptm < 0) return throw_runtime_exception(env, "Cannot open /dev/ptmx");

#ifdef LACKS_PTSNAME_R
    char* devname;
#else
    char devname[64];
#endif
    if (grantpt(ptm) || unlockpt(ptm) ||
#ifdef LACKS_PTSNAME_R
            (devname = ptsname(ptm)) == NULL
#else
            ptsname_r(ptm, devname, sizeof(devname))
#endif
       ) {
        close(ptm);
        return throw_runtime_exception(env, "Cannot grantpt()/unlockpt()/ptsname_r() on /dev/ptmx");
    }

    // Enable UTF-8 mode and disable flow control to prevent Ctrl+S from locking up the display.
    struct termios tios;
    if (tcgetattr(ptm, &tios) != 0) {
        close(ptm);
        return throw_runtime_exception(env, "Cannot read PTY attributes");
    }
    tios.c_iflag |= IUTF8;
    tios.c_iflag &= ~(IXON | IXOFF);
    tcsetattr(ptm, TCSANOW, &tios);

    /** Set initial winsize. */
    struct winsize sz = { .ws_row = (unsigned short) rows, .ws_col = (unsigned short) columns };
    ioctl(ptm, TIOCSWINSZ, &sz);

    int probe = 0;
    for (char **var = envp; var && *var; ++var)
        if (strcmp(*var, "KLYRO_PTY_STARTUP_PROBE=1") == 0) probe = 1;
    pid_t pid = fork();
    if (pid < 0) {
        close(ptm);
        return throw_runtime_exception(env, "Fork failed");
    } else if (pid > 0) {
        *pProcessId = (int) pid;
        return ptm;
    } else {
        startup_stage(probe, "pty-forked");
        // Clear signals which the Android java process may have blocked:
        sigset_t signals_to_unblock;
        sigfillset(&signals_to_unblock);
        sigprocmask(SIG_UNBLOCK, &signals_to_unblock, 0);

        startup_stage(probe, "pty-signals");
        int reset_signals[] = {SIGHUP, SIGINT, SIGQUIT, SIGTERM, SIGPIPE, SIGCHLD, SIGTSTP, SIGTTIN, SIGTTOU};
        for (size_t i = 0; i < sizeof(reset_signals) / sizeof(reset_signals[0]); ++i)
            signal(reset_signals[i], SIG_DFL);
        startup_stage(probe, "pty-setsid");
        close(ptm);
        // The child PID becomes its process-group ID; Java can then terminate
        // the shell and all descendants with kill(-pid, signal).
        if (setsid() < 0) _exit(126);

        startup_stage(probe, "pty-slave-open");
        int pts = open(devname, O_RDWR);
        if (pts < 0) _exit(126);

        startup_stage(probe, "pty-dup");
        for (int fd = 0; fd < 3; ++fd) {
            if (dup2(pts, fd) < 0) _exit(126);
        }
        if (pts > 2) close(pts);

        // Keep runtime-owned descriptors usable until exec, but never pass
        // them to the command. Closing the slave above reserves a slot for
        // enumeration even when the process is at its descriptor limit.
        startup_stage(probe, "pty-list-fds");
        DIR* self_dir = opendir("/proc/self/fd");
        if (!self_dir) _exit(126);
        int self_dir_fd = dirfd(self_dir);
        struct dirent* entry;
        for (;;) {
            errno = 0;
            entry = readdir(self_dir);
            if (!entry) {
                if (errno) _exit(126);
                break;
            }
            int fd = atoi(entry->d_name);
            if (fd > 2 && fd != self_dir_fd && fcntl(fd, F_SETFD, FD_CLOEXEC) < 0)
                _exit(126);
        }
        startup_stage(probe, "pty-close-dir");
        closedir(self_dir);

        startup_stage(probe, "pty-chdir");
        if (chdir(cwd) != 0) {
            char* error_message;
            // No need to free asprintf()-allocated memory since doing execvp() or exit() below.
            if (asprintf(&error_message, "chdir(\"%s\")", cwd) == -1) error_message = "chdir()";
            perror(error_message);
            _exit(126);
        }
        // Absolute and relative path commands already have a complete envp.
        // Avoid mutating libc environment state in the forked, multithreaded app.
        // execvp retains its PATH and script-without-shebang fallback below.
        if (strchr(cmd, '/') != NULL) {
            startup_stage(probe, "pty-execve");
            execve(cmd, argv, envp);
            if (errno != ENOEXEC) goto exec_failed;
        }
        startup_stage(probe, "pty-env");
        clearenv();
        if (envp) for (; *envp; ++envp) putenv(*envp);
        execvp(cmd, argv);
exec_failed:;
        // Show terminal output about failing exec() call:
        char* error_message;
        if (asprintf(&error_message, "exec(\"%s\")", cmd) == -1) error_message = "exec()";
        perror(error_message);
        _exit(1);
    }
}

JNIEXPORT jint JNICALL Java_com_termux_terminal_JNI_createSubprocess(
        JNIEnv* env,
        jclass TERMUX_UNUSED(clazz),
        jstring cmd,
        jstring cwd,
        jobjectArray args,
        jobjectArray envVars,
        jintArray processIdArray,
        jint rows,
        jint columns)
{
    if (!cmd || !cwd || !processIdArray || (*env)->GetArrayLength(env, processIdArray) < 1) {
        return throw_runtime_exception(env, "Invalid command, working directory, or process ID array");
    }

    jsize arg_count = args ? (*env)->GetArrayLength(env, args) : 0;
    jsize env_count = envVars ? (*env)->GetArrayLength(env, envVars) : 0;
    char** argv = (char**) calloc((size_t) arg_count + 1, sizeof(char*));
    char** envp = NULL;
    char* cmd_cwd = NULL;
    char* cmd_utf8 = NULL;
    int procId = 0;
    int ptm = -1;
    int result = -1;

    if (!argv) return throw_runtime_exception(env, "Couldn't allocate argv array");

    envp = (char**) calloc((size_t) env_count + 1, sizeof(char*));
    if (!envp) {
        throw_runtime_exception(env, "Couldn't allocate envp array");
        goto cleanup;
    }

    for (jsize i = 0; i < arg_count; ++i) {
        jstring arg_java_string = (jstring) (*env)->GetObjectArrayElement(env, args, i);
        if (!arg_java_string) {
            throw_runtime_exception(env, "Null argument in argv");
            goto cleanup;
        }

        char* arg_utf8 = utf8_string(env, arg_java_string);
        if (!arg_utf8) {
            (*env)->DeleteLocalRef(env, arg_java_string);
            goto cleanup;
        }

        argv[i] = arg_utf8;
        (*env)->DeleteLocalRef(env, arg_java_string);

        if (!argv[i]) {
            throw_runtime_exception(env, "Couldn't allocate argv entry");
            goto cleanup;
        }
    }

    for (jsize i = 0; i < env_count; ++i) {
        jstring env_java_string = (jstring) (*env)->GetObjectArrayElement(env, envVars, i);
        if (!env_java_string) {
            throw_runtime_exception(env, "Null environment entry");
            goto cleanup;
        }

        char* env_utf8 = utf8_string(env, env_java_string);
        if (!env_utf8) {
            (*env)->DeleteLocalRef(env, env_java_string);
            goto cleanup;
        }

        envp[i] = env_utf8;
        (*env)->DeleteLocalRef(env, env_java_string);

        if (!envp[i]) {
            throw_runtime_exception(env, "Couldn't allocate environment entry");
            goto cleanup;
        }
    }

    cmd_cwd = utf8_string(env, cwd);
    if (!cmd_cwd) goto cleanup;

    cmd_utf8 = utf8_string(env, cmd);
    if (!cmd_utf8) goto cleanup;

    ptm = create_subprocess(env, cmd_utf8, cmd_cwd, argv, envp, &procId, rows, columns);

    free(cmd_utf8);
    cmd_utf8 = NULL;
    free(cmd_cwd);
    cmd_cwd = NULL;

    if (ptm < 0) goto cleanup;

    jint process_id = (jint) procId;
    (*env)->SetIntArrayRegion(env, processIdArray, 0, 1, &process_id);
    if ((*env)->ExceptionCheck(env)) {
        kill(procId, SIGKILL);
        waitpid(procId, NULL, 0);
        close(ptm);
        ptm = -1;
        goto cleanup;
    }

    result = ptm;

cleanup:
    if (cmd_utf8) free(cmd_utf8);
    if (cmd_cwd) free(cmd_cwd);
    if (argv) {
        for (jsize i = 0; i < arg_count; ++i) free(argv[i]);
        free(argv);
    }
    if (envp) {
        for (jsize i = 0; i < env_count; ++i) free(envp[i]);
        free(envp);
    }

    return result;
}

JNIEXPORT void JNICALL Java_com_termux_terminal_JNI_setPtyWindowSize(JNIEnv* TERMUX_UNUSED(env), jclass TERMUX_UNUSED(clazz), jint fd, jint rows, jint cols)
{
    struct winsize sz = { .ws_row = (unsigned short) rows, .ws_col = (unsigned short) cols };
    ioctl(fd, TIOCSWINSZ, &sz);
}

JNIEXPORT void JNICALL Java_com_termux_terminal_JNI_setPtyUTF8Mode(JNIEnv* TERMUX_UNUSED(env), jclass TERMUX_UNUSED(clazz), jint fd)
{
    struct termios tios;
    tcgetattr(fd, &tios);
    if ((tios.c_iflag & IUTF8) == 0) {
        tios.c_iflag |= IUTF8;
        tcsetattr(fd, TCSANOW, &tios);
    }
}

JNIEXPORT jint JNICALL Java_com_termux_terminal_JNI_waitFor(JNIEnv* TERMUX_UNUSED(env), jclass TERMUX_UNUSED(clazz), jint pid)
{
    int status = 0;
    pid_t result;
    do {
        result = waitpid(pid, &status, 0);
    } while (result < 0 && errno == EINTR);
    if (result < 0) return throw_runtime_exception(env, "waitpid failed");
    if (WIFEXITED(status)) {
        return WEXITSTATUS(status);
    } else if (WIFSIGNALED(status)) {
        return -WTERMSIG(status);
    } else {
        // Should never happen - waitpid(2) says "One of the first three macros will evaluate to a non-zero (true) value".
        return 0;
    }
}

JNIEXPORT void JNICALL Java_com_termux_terminal_JNI_close(JNIEnv* TERMUX_UNUSED(env), jclass TERMUX_UNUSED(clazz), jint fileDescriptor)
{
    close(fileDescriptor);
}
