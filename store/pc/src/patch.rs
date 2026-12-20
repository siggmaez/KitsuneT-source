//! Making a release from the original and a patch (.kpatch, .mpatch, .tgpcpatch ...), on a computer.
//! The same format the phone's store reads (store/core Patch.kt, kitsunet/delta.py): a stored zip of
//! patch.json, ops.xz, literal.xz and d/N.{c,d,e}.xz. What is made is the release byte for byte and is
//! checked against its sha256, so a patch that is not for this file, or that this version cannot
//! reproduce, is refused rather than giving a broken file.

use flate2::{Compress, Compression, Crc, Decompress, FlushCompress, FlushDecompress, Status};
use serde_json::Value;
use sha2::{Digest, Sha256};
use std::fs::File;
use std::io::{BufWriter, Read, Seek, SeekFrom, Write};
use std::path::Path;
use xz2::read::XzDecoder;
use zip::ZipArchive;

const COPY: u8 = 0;
const LITERAL: u8 = 1;
const PATCHED: u8 = 2;
const DEFLATED: u8 = 8;

#[derive(Debug, Clone, PartialEq)]
pub struct About {
    pub base_sha256: String,
    pub base_size: u64,
    pub result_sha256: String,
    pub result_size: u64,
    pub level: u32,
}

pub fn about_json(text: &[u8]) -> Result<About, String> {
    let root: Value = serde_json::from_slice(text).map_err(|_| "not a patch".to_string())?;
    if root["format"].as_i64() != Some(1) || root["deflate"]["with"].as_str() != Some("jzlib-1.1.3") {
        return Err("a patch this version cannot read".into());
    }
    let s = |v: &Value| v.as_str().map(String::from).ok_or_else(|| "not a patch".to_string());
    let n = |v: &Value| v.as_u64().ok_or_else(|| "not a patch".to_string());
    Ok(About {
        base_sha256: s(&root["base"]["sha256"])?,
        base_size: n(&root["base"]["size"])?,
        result_sha256: s(&root["result"]["sha256"])?,
        result_size: n(&root["result"]["size"])?,
        level: root["deflate"]["level"].as_u64().unwrap_or(6) as u32,
    })
}

pub fn about(patch: &Path) -> Result<About, String> {
    let mut zip = ZipArchive::new(File::open(patch).map_err(|e| e.to_string())?).map_err(|_| "not a patch".to_string())?;
    let mut text = Vec::new();
    zip.by_name("patch.json").map_err(|_| "not a patch".to_string())?.read_to_end(&mut text).map_err(|e| e.to_string())?;
    about_json(&text)
}

pub fn sha256_file(path: &Path) -> Result<String, String> {
    let mut f = File::open(path).map_err(|e| e.to_string())?;
    let mut hash = Sha256::new();
    let mut block = vec![0u8; 1 << 20];
    loop {
        let n = f.read(&mut block).map_err(|e| e.to_string())?;
        if n == 0 {
            break;
        }
        hash.update(&block[..n]);
    }
    Ok(hex::encode(hash.finalize()))
}

struct Made {
    index: i32,
    from: u64,
    packed: u64,
    method: u8,
    plain: u64,
    to_method: u8,
    to_plain: u64,
    to_packed: u64,
    crc: u32,
}

enum Step {
    Copy(u64, u64),
    Carried(u64),
    Made(Made),
}

fn xz_all(zip: &mut ZipArchive<File>, name: &str) -> Result<Vec<u8>, String> {
    let entry = zip.by_name(name).map_err(|_| "the patch is cut short".to_string())?;
    let mut out = Vec::new();
    XzDecoder::new(entry).read_to_end(&mut out).map_err(|_| "the patch is damaged".to_string())?;
    Ok(out)
}

struct Reader<'a>(&'a [u8], usize);
impl Reader<'_> {
    fn take(&mut self, n: usize) -> Result<&[u8], String> {
        let end = self.1 + n;
        let got = self.0.get(self.1..end).ok_or_else(|| "the patch is damaged".to_string())?;
        self.1 = end;
        Ok(got)
    }
    fn u8(&mut self) -> Result<u8, String> { Ok(self.take(1)?[0]) }
    fn u32(&mut self) -> Result<u32, String> { Ok(u32::from_le_bytes(self.take(4)?.try_into().unwrap())) }
    fn u64(&mut self) -> Result<u64, String> { Ok(u64::from_le_bytes(self.take(8)?.try_into().unwrap())) }
}

fn steps(zip: &mut ZipArchive<File>) -> Result<Vec<Step>, String> {
    let bytes = xz_all(zip, "ops.xz")?;
    let mut r = Reader(&bytes, 0);
    let count = r.u32()?;
    let mut out = Vec::with_capacity(count as usize);
    for _ in 0..count {
        out.push(match r.u8()? {
            COPY => Step::Copy(r.u64()?, r.u64()?),
            LITERAL => Step::Carried(r.u64()?),
            PATCHED => Step::Made(Made {
                index: r.u32()? as i32, from: r.u64()?, packed: r.u64()?, method: r.u8()?, plain: r.u64()?,
                to_method: r.u8()?, to_plain: r.u64()?, to_packed: r.u64()?, crc: r.u32()?,
            }),
            _ => return Err("a patch this version cannot read".into()),
        });
    }
    Ok(out)
}

fn inflate(packed: &[u8], size: usize) -> Result<Vec<u8>, String> {
    let mut d = Decompress::new(false);
    let mut out = vec![0u8; size];
    let status = d.decompress(packed, &mut out, FlushDecompress::Finish).map_err(|_| "this is not the file the patch is for".to_string())?;
    if d.total_out() as usize != size || !matches!(status, Status::StreamEnd | Status::Ok | Status::BufError) {
        return Err("this is not the file the patch is for".into());
    }
    Ok(out)
}

/// A raw deflate stream by zlib (the build used jzlib, a port of zlib 1.1.3; a result that differs is refused by the hash).
pub fn deflate(data: &[u8], level: u32) -> Vec<u8> {
    let mut c = Compress::new(Compression::new(level), false);
    let mut out = Vec::with_capacity(data.len() / 2 + 64);
    loop {
        let before = c.total_in() as usize;
        out.reserve(1 << 16);
        let status = c.compress_vec(&data[before..], &mut out, FlushCompress::Finish).expect("deflate cannot fail on memory");
        if matches!(status, Status::StreamEnd) {
            break;
        }
    }
    out
}

fn bspatch(old: &[u8], size: usize, control: &[u8], diff: &[u8], extra: &[u8]) -> Result<Vec<u8>, String> {
    let mut fresh = vec![0u8; size];
    let (mut c, mut d, mut e) = (0usize, 0usize, 0usize);
    let (mut to, mut from) = (0usize, 0i64);
    let bad = || "the patch is damaged".to_string();
    while to < size {
        let row = control.get(c..c + 24).ok_or_else(|| "the patch is cut short".to_string())?;
        c += 24;
        let add = i64::from_le_bytes(row[0..8].try_into().unwrap());
        let take = i64::from_le_bytes(row[8..16].try_into().unwrap());
        let seek = i64::from_le_bytes(row[16..24].try_into().unwrap());
        if add < 0 || take < 0 || to as i64 + add + take > size as i64 {
            return Err(bad());
        }
        let (add, take) = (add as usize, take as usize);
        fresh[to..to + add].copy_from_slice(diff.get(d..d + add).ok_or_else(bad)?);
        d += add;
        for i in 0..add {
            let at = from + i as i64;
            if at >= 0 && (at as usize) < old.len() {
                fresh[to + i] = fresh[to + i].wrapping_add(old[at as usize]);
            }
        }
        to += add;
        from += add as i64;
        fresh[to..to + take].copy_from_slice(extra.get(e..e + take).ok_or_else(bad)?);
        e += take;
        to += take;
        from += seek;
    }
    Ok(fresh)
}

fn made(zip: &mut ZipArchive<File>, base: &mut File, m: &Made, level: u32) -> Result<Vec<u8>, String> {
    let mut packed = vec![0u8; m.packed as usize];
    base.seek(SeekFrom::Start(m.from)).map_err(|e| e.to_string())?;
    base.read_exact(&mut packed).map_err(|_| "the file ends before the patch is done with it".to_string())?;
    let old = if m.method == DEFLATED { inflate(&packed, m.plain as usize)? } else { packed };
    let c = xz_all(zip, &format!("d/{}.c.xz", m.index))?;
    let d = xz_all(zip, &format!("d/{}.d.xz", m.index))?;
    let e = xz_all(zip, &format!("d/{}.e.xz", m.index))?;
    let fresh = bspatch(&old, m.to_plain as usize, &c, &d, &e)?;
    let mut crc = Crc::new();
    crc.update(&fresh);
    if crc.sum() != m.crc {
        return Err("a patched file does not check out".into());
    }
    let raw = if m.to_method == DEFLATED { deflate(&fresh, level) } else { fresh };
    if raw.len() as u64 != m.to_packed {
        return Err("the build's compressor is needed to make this file exactly".into());
    }
    Ok(raw)
}

/// Makes the release at [out] from the original at [base]; [progress] gets bytes done and bytes in all.
pub fn apply(base: &Path, patch: &Path, out: &Path, progress: &dyn Fn(u64, u64)) -> Result<(), String> {
    let result = apply_inner(base, patch, out, progress);
    if result.is_err() {
        let _ = std::fs::remove_file(out);
    }
    result
}

fn apply_inner(base: &Path, patch: &Path, out: &Path, progress: &dyn Fn(u64, u64)) -> Result<(), String> {
    let mut zip = ZipArchive::new(File::open(patch).map_err(|e| e.to_string())?).map_err(|_| "not a patch".to_string())?;
    let mut text = Vec::new();
    zip.by_name("patch.json").map_err(|_| "not a patch".to_string())?.read_to_end(&mut text).map_err(|e| e.to_string())?;
    let about = about_json(&text)?;
    let mut source = File::open(base).map_err(|e| e.to_string())?;
    if source.metadata().map_err(|e| e.to_string())?.len() != about.base_size {
        return Err("this is not the file the patch is for".into());
    }
    let all = steps(&mut zip)?;
    let literal = xz_all(&mut zip, "literal.xz").unwrap_or_default();
    let mut lit = 0usize;
    let mut target = BufWriter::with_capacity(1 << 20, File::create(out).map_err(|e| e.to_string())?);
    let mut hash = Sha256::new();
    let mut done = 0u64;
    let mut told = 0u64;
    let mut put = |bytes: &[u8], target: &mut BufWriter<File>| -> Result<(), String> {
        target.write_all(bytes).map_err(|_| "no room to save".to_string())?;
        hash.update(bytes);
        done += bytes.len() as u64;
        if done - told >= 1 << 22 {
            told = done;
            progress(done, about.result_size);
        }
        Ok(())
    };
    let mut block = vec![0u8; 1 << 20];
    for step in &all {
        match step {
            Step::Copy(from, length) => {
                source.seek(SeekFrom::Start(*from)).map_err(|e| e.to_string())?;
                let mut left = *length;
                while left > 0 {
                    let n = block.len().min(left as usize);
                    source.read_exact(&mut block[..n]).map_err(|_| "the file ends before the patch is done with it".to_string())?;
                    put(&block[..n], &mut target)?;
                    left -= n as u64;
                }
            }
            Step::Carried(length) => {
                let end = lit + *length as usize;
                let bytes = literal.get(lit..end).ok_or_else(|| "the patch is cut short".to_string())?;
                lit = end;
                put(bytes, &mut target)?;
            }
            Step::Made(m) => {
                let bytes = made(&mut zip, &mut source, m, about.level)?;
                put(&bytes, &mut target)?;
            }
        }
    }
    target.flush().map_err(|_| "no room to save".to_string())?;
    progress(done, about.result_size);
    if done != about.result_size || hex::encode(hash.finalize()) != about.result_sha256.to_lowercase() {
        return Err("what was made is not the release".into());
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn bspatch_follows_the_control_tuples() {
        // old "hello world"; add 5 bytes of difference (zeros: "hello"), take " there" as it is
        let mut control = Vec::new();
        for n in [5i64, 6, 0] {
            control.extend_from_slice(&n.to_le_bytes());
        }
        let got = bspatch(b"hello world", 11, &control, &[0, 0, 0, 0, 0], b" there").unwrap();
        assert_eq!(got, b"hello there");
        assert!(bspatch(b"x", 11, &control[..10], &[], &[]).is_err());
    }

    #[test]
    fn deflate_round_trips() {
        let data: Vec<u8> = (0..20000u32).map(|i| (i % 251) as u8).collect();
        let packed = deflate(&data, 6);
        assert_eq!(inflate(&packed, data.len()).unwrap(), data);
    }

    #[test]
    fn patch_json_is_read_or_refused() {
        let ok = br#"{"format":1,"deflate":{"with":"jzlib-1.1.3","level":6},"base":{"sha256":"a","size":3},"result":{"sha256":"b","size":4}}"#;
        assert_eq!(about_json(ok).unwrap().result_size, 4);
        assert!(about_json(br#"{"format":2}"#).is_err());
        assert!(about_json(b"nope").is_err());
    }

    /// A real patch (made by kitsunet/delta.py from test-data/base.zip to test-data/target.zip) applied end to end.
    #[test]
    fn a_patch_makes_the_release_byte_for_byte() {
        let dir = Path::new(env!("CARGO_MANIFEST_DIR")).join("test-data");
        let out = std::env::temp_dir().join("kitsustore-test-made.zip");
        let seen = std::cell::Cell::new(0u64);
        apply(&dir.join("base.zip"), &dir.join("update.tgpcpatch"), &out, &|done, _| seen.set(done)).unwrap();
        assert_eq!(std::fs::read(&out).unwrap(), std::fs::read(dir.join("target.zip")).unwrap());
        assert_eq!(about(&dir.join("update.tgpcpatch")).unwrap().base_sha256, sha256_file(&dir.join("base.zip")).unwrap());
        // the wrong original is refused, and nothing is left behind
        let wrong = dir.join("target.zip");
        assert!(apply(&wrong, &dir.join("update.tgpcpatch"), &out, &|_, _| {}).is_err());
        assert!(!out.exists());
        let _ = std::fs::remove_file(&out);
    }
}
