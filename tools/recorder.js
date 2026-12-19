"use strict";
const byId = id => document.getElementById(id);
const video = byId("video");
const mode = byId("mode");
const samples = [];
let selected;

function report(message) {
    byId("status").textContent = message;
}

function resetPoint() {
    selected = undefined;
    byId("x").value = byId("y").value = "";
    byId("contact").value = "unknown";
}

function updateButtons() {
    mode.disabled = byId("file").disabled = samples.length > 0;
    byId("save").disabled = byId("undo").disabled = samples.length === 0;
    byId("save").textContent = "Lưu " + samples.length + " mẫu JSONL";
}

mode.onchange = () => {
    resetPoint();
    byId("observation").hidden = mode.value === "label";
    byId("label").hidden = mode.value !== "label";
};
mode.onchange();
byId("file").onchange = event => {
    const file = event.target.files[0];
    if (!file) return;
    resetPoint();
    if (video.src) URL.revokeObjectURL(video.src);
    video.src = URL.createObjectURL(file);
};
video.onloadedmetadata = () => {
    byId("seek").max = Math.floor(video.duration * 1000);
    report(video.videoWidth + " × " + video.videoHeight + " px");
};
video.onerror = () => report("Không đọc được video này.");
video.ontimeupdate = () => {
    const stamp = Math.round(video.currentTime * 1000);
    byId("seek").value = stamp;
    byId("time").textContent = stamp + " ms";
};
video.onplay = video.onseeking = resetPoint;
byId("play").onclick = () => {
    if (video.src) video.paused ? video.play() : video.pause();
};
function seek(time) {
    if (!video.src) return;
    video.pause();
    video.currentTime = Math.max(0, Math.min(time, video.duration));
}
byId("seek").oninput = event => seek(Number(event.target.value) / 1000);
byId("back").onclick = () => seek(video.currentTime - .033);
byId("next").onclick = () => seek(video.currentTime + .033);
video.onclick = event => {
    if (mode.value === "label" || !video.paused || video.seeking || video.readyState < 2) return;
    const rect = video.getBoundingClientRect();
    selected = [
        Math.floor((event.clientX - rect.left) * video.videoWidth / rect.width),
        Math.floor((event.clientY - rect.top) * video.videoHeight / rect.height)
    ];
    report("Đã chọn (" + selected.join(", ") + ") px.");
};
byId("missing").onclick = () => {
    selected = null;
    report("Mốc không thấy dấu.");
};
byId("add").onclick = () => {
    if (!video.paused || video.seeking || video.readyState < 2) return report("Hãy dừng tại khung cần ghi.");
    const t_ms = Math.round(video.currentTime * 1000);
    const line = byId("line").value.trim();
    if (!line || t_ms <= (samples.at(-1)?.t_ms ?? -1)) return report("Cần mã dòng và mốc sau mẫu trước.");
    const sample = {line, t_ms};
    if (mode.value === "label") {
        const coord = id => byId(id).value === "" ? null : byId(id).valueAsNumber;
        const x = coord("x"), y = coord("y");
        if ((x === null) !== (y === null)) return report("Nhập đủ hai tọa độ hoặc bỏ trống cả hai.");
        sample.label = {contact: byId("contact").value, tip_x_mm: x, tip_y_mm: y};
    } else {
        if (selected === undefined) return report("Chọn điểm hoặc bấm Không thấy dấu.");
        const prefix = mode.value === "masked" ? "shaft" : "marker";
        sample.obs = {visible: selected !== null,
            [prefix + "_x_px"]: selected?.[0] ?? null, [prefix + "_y_px"]: selected?.[1] ?? null};
    }
    samples.push(sample);
    resetPoint();
    updateButtons();
    report("Đã ghi mẫu ở " + t_ms + " ms.");
};
byId("undo").onclick = () => {
    samples.pop();
    updateButtons();
    report("Đã bỏ mẫu cuối.");
};
byId("save").onclick = () => {
    const blob = new Blob(samples.map(row => JSON.stringify(row) + "\n"), {type: "application/x-ndjson"});
    const link = document.createElement("a");
    link.href = URL.createObjectURL(blob);
    link.download = "penword-" + mode.value + ".jsonl";
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 1000);
};
