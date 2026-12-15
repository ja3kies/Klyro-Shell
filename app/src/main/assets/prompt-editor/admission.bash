# Bash command admission for the pinned ble.sh editor.
# Only compares the final history entry surrounding one accepted top-level command.
_klyro_admit_reset() {
  _klyro_admit_id= _klyro_admit_line= _klyro_admit_prev=
  _klyro_admit_confirmed= _klyro_admit_epoch=
}

_klyro_admit_tail() {
  local HISTTIMEFORMAT= LC_ALL=C
  local entry
  entry=$(builtin history 1) || return 1
  if [[ ! $entry ]]; then
    _klyro_tail_id=0 _klyro_tail_line=
    return 0
  fi
  # Strip only the padded index. Preserve the command's own spacing.
  local head=${entry#"${entry%%[! ]*}"} number
  [[ $head == *'  '* ]] || return 1
  number=${head%%'  '*}
  number=${number%\*}
  [[ $number && ${#number} -le 9 && $number != *[!0-9]* ]] || return 1
  _klyro_tail_id=$number _klyro_tail_line=${head#*'  '}
}

_klyro_admit_register() {
  _klyro_admit_reset
  # Shared history can be changed by external sessions between hooks. Fail closed.
  [[ -o history && ! $bleopt_history_share && ! $_ble_history_prefix &&
    $HISTSIZE != 0 && $1 && ${#1} -le 256 && $1 != [[:space:]]* &&
    $1 != *[[:cntrl:]]* ]] || return 0
  # Shell controls may alter history itself. Do not retain them.
  case $1 in ("set "*|"history "*|"builtin history "*|"history") return 0;; esac
  _klyro_admit_tail || return 0
  _klyro_admit_prev=$_klyro_tail_id
  _klyro_admit_id=$command_id
  _klyro_admit_line=$1
  _klyro_admit_epoch=${_klyro_prompt_generation-}
  return 0
}

_klyro_admit_preexec() {
  [[ $_klyro_admit_id && $_klyro_admit_id == "$BLE_COMMAND_ID" &&
    $_klyro_admit_line == "$1" ]] || return 0
  _klyro_admit_tail || return 0
  (( _klyro_tail_id == _klyro_admit_prev + 1 )) || return 0
  [[ $_klyro_tail_line == "$1" ]] || return 0
  _klyro_admit_confirmed=1
  return 0
}

_klyro_admit_postexec() {
  local status=$? accepted=$_klyro_admit_confirmed id=$_klyro_admit_id line=$_klyro_admit_line
  local epoch=$_klyro_admit_epoch
  _klyro_admit_reset
  if [[ $accepted && $id == "$BLE_COMMAND_ID" && $line == "$1" ]]; then
    _klyro_prompt_record "$status" "$line" "$epoch"
  fi
  return 0
}

_klyro_admit_reset
blehook exec_register+=_klyro_admit_register
blehook PREEXEC+=_klyro_admit_preexec
blehook POSTEXEC+=_klyro_admit_postexec
