# 측정용 MySQL에서 시나리오를 실행한다. 사용: run.ps1 <시나리오 이름> [-Only <이름 앞부분,...>] [-Explain] [-Save <결과 이름>]
param([Parameter(Mandatory)][string]$Scenario, [string]$Only, [switch]$Explain, [string]$Save)
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$sql = Join-Path $here "scenarios\$Scenario.mysql.sql"
if (-not (Test-Path $sql)) { throw "시나리오 파일이 없습니다: $sql" }
$container = 'soomgil-db-compare-mysql-1'
if ((docker ps --filter "name=$container" --filter 'health=healthy' --format '{{.Names}}') -ne $container) { throw "측정용 MySQL이 꺼져 있습니다. 먼저 실행하세요: docker compose -f `"$here\compose.yaml`" up -d --wait mysql" }

if ($Only) {
    $prefixes = $Only -split ','
    $blocks = [IO.File]::ReadAllText($sql) -split '(?m)^-- @' | Where-Object { $block = $_; $block.Trim() -and ($prefixes | Where-Object { $block.StartsWith($_.Trim()) }) }
    if (-not $blocks) { throw "이름이 맞는 쿼리가 없습니다: $Only" }
    $sql = Join-Path $env:TEMP 'soomgil-bench-only.sql'
    [IO.File]::WriteAllText($sql, (($blocks | ForEach-Object { "-- @$_" }) -join ''))
}

if ($Explain) {
    $body = foreach ($block in ([IO.File]::ReadAllText($sql) -split '(?m)^-- @' | Where-Object { $_.Trim() })) {
        $name, $query = $block -split "`n", 2
        "select '== $($name.Trim())' as '';`nexplain analyze $($query.Trim().TrimEnd(';'));"
    }
    $temp = New-TemporaryFile
    [IO.File]::WriteAllText($temp, ($body -join "`n"))
    docker cp -q $temp "${container}:/tmp/explain.sql"
    Remove-Item $temp
    $result = docker exec -e MYSQL_PWD=bench-only $container sh -c 'mysql -uroot --default-character-set=utf8mb4 -N -r < /tmp/explain.sql'
    $extension = 'explain.txt'
} else {
    $java = Get-ChildItem "$HOME\.jdks\*21*\bin\java.exe" | Select-Object -First 1 -ExpandProperty FullName
    if (-not $java) { $java = 'java' }
    $driver = Get-ChildItem "$HOME\.gradle\caches\modules-2\files-2.1\com.mysql\mysql-connector-j" -Recurse -Filter 'mysql-connector-j-*.jar' | Where-Object Name -NotLike '*sources*' | Select-Object -First 1 -ExpandProperty FullName
    if (-not $driver) { throw 'MySQL 드라이버가 없습니다. 먼저 gradlew.bat build -x test를 실행하세요.' }
    $url = 'jdbc:mysql://127.0.0.1:13307/soomgil?connectionTimeZone=UTC&characterEncoding=UTF-8&connectionCollation=utf8mb4_0900_bin'
    $result = & $java -cp $driver "$here\Bench.java" $url root bench-only $sql | ForEach-Object { Write-Host $_; $_ }
    $extension = 'tsv'
}
if ($LASTEXITCODE -ne 0) { throw '실행에 실패했습니다.' }
if ($Explain) { $result | Write-Host }
if ($Save) {
    $target = Join-Path $here "results\$Save.$extension"
    [IO.File]::WriteAllText($target, (($result -join "`n") + "`n"))
    Write-Host "저장: $target"
}
