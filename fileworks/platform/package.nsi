Unicode true
RequestExecutionLevel user
Name "${APP} ${VER}"
Icon "build\wattle.ico"
OutFile "dist\${APP}-${VER}-Setup.exe"
InstallDir "$LOCALAPPDATA\WattleSuite\${APP}"
Page instfiles
UninstPage uninstConfirm
UninstPage instfiles
Section
 SetOutPath "$INSTDIR"
 File "build\${APP}\*"
 WriteUninstaller "$INSTDIR\Uninstall.exe"
 CreateDirectory "$SMPROGRAMS\Wattle Suite"
 CreateShortCut "$DESKTOP\${APP}.lnk" "$INSTDIR\${APP}.exe"
 CreateShortCut "$SMPROGRAMS\Wattle Suite\${APP}.lnk" "$INSTDIR\${APP}.exe"
 WriteINIStr "$SMPROGRAMS\Wattle Suite\${APP} online.url" "InternetShortcut" "URL" "${WEB}"
 !ifdef IRIS
 CreateShortCut "$SMPROGRAMS\Wattle Suite\Iris voice.lnk" "$INSTDIR\IrisVoice.exe"
 !endif
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\Wattle${APP}" "DisplayName" "${APP} ${VER}"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\Wattle${APP}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd
Section "Uninstall"
 Delete "$DESKTOP\${APP}.lnk"
 Delete "$SMPROGRAMS\Wattle Suite\${APP}.lnk"
 Delete "$SMPROGRAMS\Wattle Suite\${APP} online.url"
 !ifdef IRIS
 Delete "$SMPROGRAMS\Wattle Suite\Iris voice.lnk"
 Delete "$INSTDIR\IrisVoice.exe"
 !endif
 RMDir "$SMPROGRAMS\Wattle Suite"
 Delete "$INSTDIR\${APP}.exe"
 Delete "$INSTDIR\index.html"
 Delete "$INSTDIR\Uninstall.exe"
 Delete "$INSTDIR\Dictionary-licence.txt"
 Delete "$INSTDIR\fflate-licence.txt"
 Delete "$INSTDIR\nspell-licence.txt"
 RMDir "$INSTDIR"
 DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\Wattle${APP}"
SectionEnd
