# The directory is provisioned per session. This channel accepts data, not shell code.
[[ -n ${KLYRO_PROMPT_MAILBOX-} && -d $KLYRO_PROMPT_MAILBOX &&
    ! -L $KLYRO_PROMPT_MAILBOX ]] || return 1
_klyro_prompt_dir=$KLYRO_PROMPT_MAILBOX
unset KLYRO_PROMPT_MAILBOX
_klyro_prompt_generation= _klyro_prompt_revision=
_klyro_prompt_snapshot=()

_klyro_prompt_read_generation() {
  local file=$_klyro_prompt_dir/snapshot
  latest=
  [[ -f $file && ! -L $file ]] || return 1
  {
    IFS= read -r -n 33 latest && [[ $latest =~ ^[0-9a-f]{32}$ ]] || return 1
    IFS= read -r -n 20 revision && [[ $revision =~ ^[0-9]{1,19}$ ]]
  } < "$file"
}

_klyro_prompt_load_snapshot() {
  local file=$_klyro_prompt_dir/snapshot latest= revision= line=
  _klyro_prompt_generation= _klyro_prompt_revision= _klyro_prompt_snapshot=()
  [[ -f $file && ! -L $file ]] || return 0
  {
    IFS= read -r -n 33 latest || return 0
    [[ $latest =~ ^[0-9a-f]{32}$ ]] || return 0
    IFS= read -r -n 20 revision && [[ $revision =~ ^[0-9]{1,19}$ ]] || return 0
    while (( ${#_klyro_prompt_snapshot[@]} < 512 )) && IFS= read -r -n 257 line; do
      if [[ ! $line || ${#line} -gt 256 || $line == *[[:cntrl:]]* ]]; then
        _klyro_prompt_snapshot=()
        return 0
      fi
      _klyro_prompt_snapshot+=("$line")
    done
    _klyro_prompt_generation=$latest _klyro_prompt_revision=$revision
  } < "$file"
}

_klyro_prompt_suggest() {
  local latest= revision= line=
  _klyro_prompt_read_generation || return 1
  if [[ $latest != "$_klyro_prompt_generation" || $revision != "$_klyro_prompt_revision" ]]; then
    _klyro_prompt_load_snapshot
    [[ -n $_klyro_prompt_generation ]] || return 1
  fi
  for line in "${_klyro_prompt_snapshot[@]}"; do
    if [[ $line == "$1"* && $line != "$1" ]]; then
      candidate=$line
      return 0
    fi
  done
  return 1
}

_klyro_prompt_candidate_current() {
  local latest= revision=
  _klyro_prompt_read_generation && [[ $latest == "$_klyro_prompt_generation" ]]
}

_klyro_prompt_record() {
  local status=$1 line=$2 generation=$3 latest= revision= lower=${2,,}
  local assignment='(^|[[:space:]])[a-z_][a-z0-9_]*='
  local apparent_secret='authorization|bearer|password|passphrase|passwd|secret|api[_-]?key|token|credential|[a-z][a-z0-9+.-]*://[^/[:space:]]+@|[a-z0-9_+/=-]{32,}'
  [[ $status =~ ^(0|[1-9][0-9]?[0-9]?)$ && $line && ${#line} -le 256 &&
    $line != [[:space:]]* && $line != *[[:cntrl:]]* &&
    ! $lower =~ $assignment && ! $lower =~ $apparent_secret ]] || return 0
  case $lower in (export\ *|set\ *|history|history\ *|builtin\ history*|sshpass|sshpass\ *) return 0;; esac
  _klyro_prompt_read_generation && [[ $generation == "$latest" ]] || return 0
  (
    umask 077
    set -C
    local staging=$_klyro_prompt_dir/.event-$BASHPID
    # Keep one pending event; don't accumulate raw command files if the app stops reading.
    builtin printf '%s\n%s\n%s\n' "$generation" "$status" "$line" > "$staging" &&
      command ln -- "$staging" "$_klyro_prompt_dir/event" 2>/dev/null
    command rm -f -- "$staging"
  ) 2>/dev/null
  return 0
}
