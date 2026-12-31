FROM mcr.microsoft.com/dotnet/sdk:10.0-alpine AS build
WORKDIR /src
COPY src/ModulePedagogiqueService.csproj .
RUN --mount=type=cache,id=smartfaculty-nuget,target=/root/.nuget/packages,sharing=locked dotnet restore
COPY src .
RUN --mount=type=cache,id=smartfaculty-nuget,target=/root/.nuget/packages,sharing=locked dotnet publish -c Release -o /app --no-restore

FROM mcr.microsoft.com/dotnet/aspnet:10.0-alpine
WORKDIR /app
USER $APP_UID
COPY --from=build /app .
ENV ASPNETCORE_HTTP_PORTS=8091
ENTRYPOINT ["dotnet", "ModulePedagogiqueService.dll"]
