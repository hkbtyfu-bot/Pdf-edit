import { Filesystem, Directory } from "@capacitor/filesystem";
import { Share } from "@capacitor/share";

// Expose the official Capacitor plugin APIs for the existing classic-script app.
window.PDFCapacitorPlugins = { Filesystem, Share, Directory };
