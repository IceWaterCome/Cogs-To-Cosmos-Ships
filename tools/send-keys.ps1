param([string]$Keys = "", [int]$HoldMs = 1000, [string]$Click = "", [string]$Move = "", [switch]$Close)
# Usage: send-keys.ps1 -Keys W+SPACE -HoldMs 1000 | -Click "x,y;x,y" (does not reach GLFW yet) | -Close
# Shift does not register this way: bind sneak to a letter (Z) in run/options.txt for tests.
# Posts key down/up messages to the dev client window only (title "Minecraft* 1.21.1", java process in cogs-to-cosmos-ships).
Add-Type @"
using System; using System.Runtime.InteropServices; using System.Text;
public class W {
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc p, IntPtr l);
  [DllImport("user32.dll")] public static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern uint MapVirtualKey(uint c, uint t);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
  [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr h, out RECT r);
}
"@
$devPids = Get-CimInstance Win32_Process -Filter "name='java.exe'" | Where-Object { $_.CommandLine -match 'cogs-to-cosmos-ships' } | ForEach-Object { [uint32]$_.ProcessId }
$script:hwnd = [IntPtr]::Zero
[W]::EnumWindows({ param($h, $l)
  $sb = New-Object System.Text.StringBuilder 256; [void][W]::GetWindowText($h, $sb, 256)
  $p = 0; [void][W]::GetWindowThreadProcessId($h, [ref]$p)
  if ($sb.ToString() -like 'Minecraft*' -and $devPids -contains $p) { $script:hwnd = $h; return $false }
  return $true }, [IntPtr]::Zero) | Out-Null
if ($script:hwnd -eq [IntPtr]::Zero) { Write-Output "dev window not found"; exit 1 }
if ($Close) { [void][W]::PostMessage($script:hwnd, 0x10, [IntPtr]0, [IntPtr]0); Write-Output "close sent"; exit 0 }
if ($Move) {
  # Mouse moves "dx,dy,steps": with rawMouseInput:false in options.txt, GLFW reads WM_MOUSEMOVE relative to the window centre
  $m = $Move.Split(','); Add-Type -AssemblyName System.Windows.Forms
  $rect = New-Object W+RECT; [void][W]::GetClientRect($script:hwnd, [ref]$rect); $cx = [int]($rect.Right / 2); $cy = [int]($rect.Bottom / 2)
  for ($i = 0; $i -lt [int]$m[2]; $i++) {
    $lp = [IntPtr]((($cy + [int]$m[1]) -shl 16) -bor (($cx + [int]$m[0]) -band 0xFFFF))
    [void][W]::PostMessage($script:hwnd, 0x200, [IntPtr]0, $lp); Start-Sleep -Milliseconds 50 }
  Write-Output "moved $Move"; exit 0 }
if ($Click) {
  foreach ($pt in $Click.Split(';')) { $xy = $pt.Split(','); $lp = [IntPtr](([int]$xy[1] -shl 16) -bor [int]$xy[0])
    [void][W]::PostMessage($script:hwnd, 0x200, [IntPtr]0, $lp); Start-Sleep -Milliseconds 120
    [void][W]::PostMessage($script:hwnd, 0x201, [IntPtr]1, $lp); Start-Sleep -Milliseconds 80
    [void][W]::PostMessage($script:hwnd, 0x202, [IntPtr]0, $lp); Start-Sleep -Milliseconds 200 }
  Write-Output "clicked $Click"; exit 0 }
$vk = @{ W=0x57; A=0x41; S=0x53; D=0x44; V=0x56; I=0x49; E=0x45; F=0x46; J=0x4A; L=0x4C; M=0x4D; Q=0x51; R=0x52; Z=0x5A; X=0x58; C=0x43; SPACE=0x20; LEFT=0x25; UP=0x26; RIGHT=0x27; DOWN=0x28; SHIFT=0x10; LSHIFT=0xA0; ESC=0x1B; TAB=0x09; ENTER=0x0D; P=0x50; N1=0x31; N2=0x32; N3=0x33; F5=0x74 }
$codes = $Keys.Split('+') | ForEach-Object { $vk[$_.ToUpper()] }
function Get-Ext($c) { if ($c -ge 0x25 -and $c -le 0x28) { 1 -shl 24 } else { 0 } }  # arrows are extended keys
foreach ($c in $codes) { $sc = [W]::MapVirtualKey($c, 0); [void][W]::PostMessage($script:hwnd, 0x100, [IntPtr]$c, [IntPtr](1 -bor ($sc -shl 16) -bor (Get-Ext $c))) }
Start-Sleep -Milliseconds $HoldMs
foreach ($c in $codes) { $sc = [W]::MapVirtualKey($c, 0); [void][W]::PostMessage($script:hwnd, 0x101, [IntPtr]$c, [IntPtr](1 -bor ($sc -shl 16) -bor (Get-Ext $c) -bor (3 -shl 30))) }
Write-Output "sent $Keys for $HoldMs ms"
