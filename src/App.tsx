import { useMemo, useState } from 'react';
import {
  Check,
  Copy,
  Download,
  FileCode2,
  FolderTree,
  Search,
  ShieldCheck,
  Smartphone,
  Terminal,
} from 'lucide-react';
import { PROJECT_FILES, type ProjectFile } from './projectFiles';

type ViewMode = 'explorer' | 'firebase' | 'apk';

export default function App() {
  const [viewMode, setViewMode] = useState<ViewMode>('explorer');
  const [selectedPath, setSelectedPath] = useState<string>(
    PROJECT_FILES.find((f) => f.path === 'README.md')?.path ?? PROJECT_FILES[0]?.path ?? ''
  );
  const [filterText, setFilterText] = useState('');
  const [copiedPath, setCopiedPath] = useState<string | null>(null);

  const filteredFiles = useMemo(() => {
    const q = filterText.trim().toLowerCase();
    if (!q) return PROJECT_FILES;
    return PROJECT_FILES.filter(
      (f) => f.path.toLowerCase().includes(q) || f.content.toLowerCase().includes(q)
    );
  }, [filterText]);

  const activeFile: ProjectFile | undefined = useMemo(
    () => PROJECT_FILES.find((f) => f.path === selectedPath) ?? filteredFiles[0],
    [selectedPath, filteredFiles]
  );

  const handleCopy = async (text: string, key: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedPath(key);
      setTimeout(() => setCopiedPath(null), 1800);
    } catch {
      // Clipboard blocked in some embedded contexts
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#F4F7F9] text-[#10202C]">
      {/* Top Header */}
      <header className="bg-white border-b border-[#CBD6DF] px-4 sm:px-6 py-4">
        <div className="max-w-7xl mx-auto flex flex-col md:flex-row md:items-center md:justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-xl bg-[#0E4D64] text-white flex items-center justify-center shadow-sm">
              <Smartphone className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight text-[#10202C]">
                Rezwan Chat — Android Studio Project
              </h1>
              <p className="text-sm text-[#526675]">
                Kotlin + Jetpack Compose • Firebase Auth, Firestore, Storage &amp; FCM ({PROJECT_FILES.length} files)
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setViewMode('explorer')}
              className={`px-3.5 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-1.5 ${
                viewMode === 'explorer'
                  ? 'bg-[#0E4D64] text-white'
                  : 'bg-[#E7EEF3] text-[#10202C] hover:bg-[#DAE5ED]'
              }`}
            >
              <FolderTree className="w-4 h-4" />
              Source Explorer
            </button>
            <button
              type="button"
              onClick={() => setViewMode('firebase')}
              className={`px-3.5 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-1.5 ${
                viewMode === 'firebase'
                  ? 'bg-[#0E4D64] text-white'
                  : 'bg-[#E7EEF3] text-[#10202C] hover:bg-[#DAE5ED]'
              }`}
            >
              <ShieldCheck className="w-4 h-4" />
              Firebase Setup
            </button>
            <button
              type="button"
              onClick={() => setViewMode('apk')}
              className={`px-3.5 py-2 rounded-lg text-sm font-medium transition-colors flex items-center gap-1.5 ${
                viewMode === 'apk'
                  ? 'bg-[#0E4D64] text-white'
                  : 'bg-[#E7EEF3] text-[#10202C] hover:bg-[#DAE5ED]'
              }`}
            >
              <Terminal className="w-4 h-4" />
              Signed APK Guide
            </button>
            <a
              href="/RezwanChat-Android.zip"
              download="RezwanChat-Android.zip"
              className="px-4 py-2 rounded-lg text-sm font-semibold bg-[#1B9AAA] text-white hover:bg-[#168492] transition-colors flex items-center gap-1.5 shadow-sm"
            >
              <Download className="w-4 h-4" />
              Download Project (.zip)
            </a>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto p-4 sm:p-6">
        {viewMode === 'explorer' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 h-[calc(100vh-195px)] min-h-[520px]">
            {/* File Tree */}
            <aside className="lg:col-span-4 bg-white border border-[#CBD6DF] rounded-xl flex flex-col overflow-hidden">
              <div className="p-3 border-b border-[#E7EEF3]">
                <div className="relative">
                  <Search className="w-4 h-4 text-[#526675] absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    value={filterText}
                    onChange={(e) => setFilterText(e.target.value)}
                    placeholder="Filter files or code..."
                    className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-[#CBD6DF] focus:outline-none focus:border-[#0E4D64]"
                  />
                </div>
              </div>
              <div className="flex-1 overflow-y-auto divide-y divide-[#F0F4F7]">
                {filteredFiles.map((file) => {
                  const isActive = activeFile?.path === file.path;
                  return (
                    <button
                      key={file.path}
                      type="button"
                      onClick={() => setSelectedPath(file.path)}
                      className={`w-full text-left px-3.5 py-2.5 flex items-center justify-between gap-2 text-xs font-mono transition-colors ${
                        isActive
                          ? 'bg-[#CDEAF5]/60 text-[#042634] font-semibold'
                          : 'hover:bg-[#F4F7F9] text-[#10202C]'
                      }`}
                    >
                      <span className="flex items-center gap-2 truncate">
                        <FileCode2 className="w-3.5 h-3.5 shrink-0 text-[#0E4D64]" />
                        <span className="truncate">{file.path}</span>
                      </span>
                      <span className="text-[11px] text-[#526675] shrink-0">{file.lines}L</span>
                    </button>
                  );
                })}
              </div>
            </aside>

            {/* File Content Viewer */}
            <section className="lg:col-span-8 bg-[#0B131E] text-[#EBF2F7] rounded-xl border border-[#2D4259] flex flex-col overflow-hidden">
              {activeFile ? (
                <>
                  <div className="px-4 py-2.5 bg-[#132030] border-b border-[#2D4259] flex items-center justify-between gap-3">
                    <span className="text-xs font-mono text-[#9FB2C3] truncate">
                      RezwanChat/{activeFile.path}
                    </span>
                    <button
                      type="button"
                      onClick={() => handleCopy(activeFile.content, activeFile.path)}
                      className="px-2.5 py-1 rounded bg-[#1D2E42] hover:bg-[#273D57] text-xs text-white flex items-center gap-1.5 shrink-0"
                    >
                      {copiedPath === activeFile.path ? (
                        <>
                          <Check className="w-3.5 h-3.5 text-emerald-400" />
                          Copied
                        </>
                      ) : (
                        <>
                          <Copy className="w-3.5 h-3.5" />
                          Copy
                        </>
                      )}
                    </button>
                  </div>
                  <pre className="flex-1 overflow-auto p-4 text-xs font-mono leading-relaxed whitespace-pre">
                    <code>{activeFile.content}</code>
                  </pre>
                </>
              ) : (
                <div className="flex-1 flex items-center justify-center text-sm text-[#9FB2C3]">
                  Select a file to inspect.
                </div>
              )}
            </section>
          </div>
        )}

        {viewMode === 'firebase' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            <div className="bg-white border border-[#CBD6DF] rounded-xl p-6 space-y-4">
              <h2 className="text-lg font-bold text-[#0E4D64]">
                Required Firebase Console Steps
              </h2>
              <ol className="list-decimal pl-5 space-y-2.5 text-sm text-[#10202C]">
                <li>
                  Create a Firebase project in the Firebase Console and register an Android app with package ID{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">com.rezwan.chat</code>.
                </li>
                <li>
                  Add your debug and release <strong>SHA-1</strong> and <strong>SHA-256</strong> fingerprints (run{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">./gradlew signingReport</code>).
                </li>
                <li>
                  Enable <strong>Authentication → Sign-in method → Google</strong>, then download{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">google-services.json</code> into{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">RezwanChat/app/google-services.json</code>.
                </li>
                <li>
                  Provision Cloud Firestore and Firebase Storage, then deploy{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">firestore.rules</code>,{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">firestore.indexes.json</code>, and{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">storage.rules</code>.
                </li>
                <li>
                  Optional for background push delivery: add a Firebase Cloud Function on{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">notifications/{'{id}'}</code>{' '}
                  to send FCM pushes to{' '}
                  <code className="px-1.5 py-0.5 rounded bg-[#E7EEF3] font-mono text-xs">users_private/{'{uid}'}.fcmToken</code>.
                </li>
              </ol>
            </div>

            <div className="bg-white border border-[#CBD6DF] rounded-xl p-6 space-y-4">
              <h2 className="text-lg font-bold text-[#0E4D64]">
                Implemented vs Configuration Required
              </h2>
              <div className="space-y-3 text-sm">
                <div>
                  <h3 className="font-semibold text-[#10202C] mb-1">Implemented in Source Code</h3>
                  <ul className="list-disc pl-5 space-y-1 text-[#526675]">
                    <li>Google Sign-In (Credential Manager) + profile creation &amp; sign-out</li>
                    <li>Privacy-preserving friend search (SHA-256 email lookup, @handle, name), requests, and friend profiles</li>
                    <li>Role-based groups (Admin vs Member permissions, Storage group DPs, member management)</li>
                    <li>24-hour text &amp; photo statuses with expiry countdown &amp; private DM + notification responses</li>
                    <li>Profile DP upload/removal, FCM service, non-overlapping &ldquo;by Rezwan&rdquo; watermark, and security rules</li>
                  </ul>
                </div>
                <div>
                  <h3 className="font-semibold text-[#10202C] mb-1">Requires External Setup</h3>
                  <ul className="list-disc pl-5 space-y-1 text-[#526675]">
                    <li>Your project&apos;s <code className="font-mono text-xs">app/google-services.json</code> (no secrets committed)</li>
                    <li>Firebase Console Google provider toggle &amp; SHA-1/SHA-256 registration</li>
                    <li>Cloud Function for server-triggered background FCM pushes (in-app notifications &amp; FCM client handler are included)</li>
                  </ul>
                </div>
              </div>
            </div>
          </div>
        )}

        {viewMode === 'apk' && (
          <div className="bg-white border border-[#CBD6DF] rounded-xl p-6 space-y-5 max-w-4xl">
            <div className="p-4 rounded-lg bg-[#FFF8E6] border border-[#F2D078] text-sm text-[#6B4E00]">
              <strong>APK Build Notice:</strong> This web workspace environment does not include the Android SDK, JDK, or Gradle toolchain, so no compiled APK was built or tested here. Download the complete project above and build your signed APK locally using the commands below.
            </div>

            <div className="space-y-3">
              <h2 className="text-lg font-bold text-[#0E4D64]">1. Create a Release Keystore &amp; Configure Signing</h2>
              <pre className="bg-[#0B131E] text-[#EBF2F7] p-4 rounded-lg text-xs font-mono overflow-x-auto">
{`keytool -genkey -v -keystore release-keystore.jks \\
  -keyalg RSA -keysize 2048 -validity 10000 -alias rezwan-chat

cp keystore.properties.example keystore.properties
# Edit keystore.properties with your keystore path and passwords`}
              </pre>
            </div>

            <div className="space-y-3">
              <h2 className="text-lg font-bold text-[#0E4D64]">2. Run Unit Tests &amp; Build Signed Release APK</h2>
              <pre className="bg-[#0B131E] text-[#EBF2F7] p-4 rounded-lg text-xs font-mono overflow-x-auto">
{`./gradlew testDebugUnitTest
./gradlew assembleRelease

# Signed APK output:
# app/build/outputs/apk/release/app-release.apk`}
              </pre>
            </div>

            <div className="space-y-3">
              <h2 className="text-lg font-bold text-[#0E4D64]">3. Deploy Firebase Rules &amp; Install on Device</h2>
              <pre className="bg-[#0B131E] text-[#EBF2F7] p-4 rounded-lg text-xs font-mono overflow-x-auto">
{`firebase deploy --only firestore:rules,firestore:indexes,storage
adb install -r app/build/outputs/apk/release/app-release.apk`}
              </pre>
            </div>
          </div>
        )}
      </main>

      {/* Non-overlapping persistent bottom-right watermark */}
      <footer className="px-4 py-1.5 bg-white/80 border-t border-[#E7EEF3] flex justify-end">
        <span className="text-[11px] font-medium tracking-wide text-[#526675]/75">
          by Rezwan
        </span>
      </footer>
    </div>
  );
}
